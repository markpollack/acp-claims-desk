package com.example.claimsdesk.micronaut;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpSchema.AgentMessageChunk;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionCancelled;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.SessionNotification;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCall;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallUpdateNotification;
import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.agent.ClaimsMeta;
import com.example.claimsdesk.micronaut.Claims.Claim;
import io.micronaut.context.BeanProvider;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * One conversation per claim, through the in-process ACP client, and its event stream: what people said, the agent's
 * answer as it arrives, its tool calls, and the end of each turn. Messages queue, one turn at a time, each with its
 * sender in {@code _meta}. Someone who subscribes later gets the conversation so far first.
 *
 * <p>Thin: the server refuses every permission request the agent makes, and shows that in the stream.
 */
@Singleton
class Chat {

    record Event(String name, Object data) {}

    /** Sent to the subscribers, not recorded, when the conversation is closed: their streams end. */
    static final Event END = new Event("end", Map.of());

    record Said(String login, String text) {}

    record Message(String text) {}

    record Tool(String id, String title, String kind, String status) {}

    record Permission(String title, String status, String by) {}

    record Done(String stopReason) {}

    record Failed(String message) {}

    private record Conversation(String sessionId, ExecutorService turns, List<Event> history, Set<Consumer<Event>> subscribers) {}

    private final BeanProvider<AcpSyncClient> agent;
    private final ClaimsAgentProperties properties;
    private final Map<Long, Conversation> byClaim = new ConcurrentHashMap<>();
    private final Map<String, Conversation> bySession = new ConcurrentHashMap<>();

    Chat(BeanProvider<AcpSyncClient> agent, ClaimsAgentProperties properties) {
        this.agent = agent;
        this.properties = properties;
    }

    /** Opens the claim's conversation, or joins it if it is open; returns its ACP session id. */
    synchronized String open(Claim claim, Actor actor) {
        Conversation open = byClaim.get(claim.id());
        if (open != null) {
            return open.sessionId();
        }
        Path workingDirectory = properties
            .workRoot()
            .resolve(claim.claimNumber() + "-" + UUID.randomUUID())
            .toAbsolutePath()
            .normalize();
        var request = new NewSessionRequest(
            workingDirectory.toString(),
            List.of(),
            null,
            ClaimsMeta.forSession(claim.claimNumber(), claim.policyNumber(), actor)
        );
        String sessionId = agent.get().newSession(request).sessionId();
        Conversation conversation = new Conversation(
            sessionId,
            Executors.newSingleThreadExecutor(),
            new ArrayList<>(),
            ConcurrentHashMap.newKeySet()
        );
        bySession.put(sessionId, conversation);
        byClaim.put(claim.id(), conversation);
        return sessionId;
    }

    /** Sends the conversation so far, then each new event; the returned action unsubscribes. */
    Runnable subscribe(Claim claim, Consumer<Event> subscriber) {
        Conversation conversation = current(claim);
        synchronized (conversation.history()) {
            subscriber.accept(new Event("open", Map.of("sessionId", conversation.sessionId())));
            conversation.history().forEach(subscriber);
            conversation.subscribers().add(subscriber);
        }
        return () -> conversation.subscribers().remove(subscriber);
    }

    /** Queues a message for the agent, from the actor; the answer arrives on the stream. */
    void send(Claim claim, Actor actor, String text) {
        Conversation conversation = current(claim);
        var request = new PromptRequest(conversation.sessionId(), List.of(new TextContent(text)), ClaimsMeta.from(actor));
        conversation.turns().execute(() -> {
            publish(conversation, "said", new Said(actor.login(), text));
            try {
                publish(conversation, "done", new Done(agent.get().prompt(request).stopReason().value()));
            } catch (RuntimeException e) {
                publish(conversation, "failed", new Failed(String.valueOf(e.getMessage())));
            }
        });
    }

    /** Ends the claim's conversation for everyone, and stops its agent CLI. */
    synchronized void close(Claim claim) {
        Conversation conversation = byClaim.remove(claim.id());
        if (conversation != null) {
            bySession.remove(conversation.sessionId());
            conversation.turns().shutdownNow();
            agent.get().closeSession(new CloseSessionRequest(conversation.sessionId()));
            conversation.subscribers().forEach(subscriber -> subscriber.accept(END));
        }
    }

    /** A session update from the agent, as the in-process client receives it. */
    void update(SessionNotification notification) {
        Conversation conversation = bySession.get(notification.sessionId());
        if (conversation == null) {
            return;
        }
        switch (notification.update()) {
            case AgentMessageChunk chunk when chunk.content() instanceof TextContent text -> publish(
                conversation,
                "message",
                new Message(text.text())
            );
            case ToolCall call -> publish(
                conversation,
                "tool",
                new Tool(call.toolCallId(), call.title(), Objects.toString(call.kind(), ""), Objects.toString(call.status(), ""))
            );
            case ToolCallUpdateNotification call -> publish(
                conversation,
                "tool",
                new Tool(call.toolCallId(), call.title(), Objects.toString(call.kind(), ""), Objects.toString(call.status(), ""))
            );
            default -> {
            }
        }
    }

    /** The agent's permission requests: the server refuses each one. */
    RequestPermissionResponse refuse(RequestPermissionRequest request) {
        Conversation conversation = bySession.get(request.sessionId());
        if (conversation != null) {
            publish(conversation, "permission", new Permission(String.valueOf(request.toolCall().title()), "refused", "server"));
        }
        return request
            .options()
            .stream()
            .filter(option -> PermissionOptionKind.REJECT_ONCE.equals(option.kind()))
            .findFirst()
            .map(option -> new RequestPermissionResponse(new PermissionSelected(option.optionId())))
            .orElseGet(() -> new RequestPermissionResponse(new PermissionCancelled()));
    }

    @PreDestroy
    void stop() {
        byClaim.values().forEach(conversation -> conversation.turns().shutdownNow());
    }

    private Conversation current(Claim claim) {
        Conversation conversation = byClaim.get(claim.id());
        if (conversation == null) {
            throw new HttpStatusException(HttpStatus.NOT_FOUND, "No conversation");
        }
        return conversation;
    }

    private static void publish(Conversation conversation, String name, Object data) {
        Event event = new Event(name, data);
        synchronized (conversation.history()) {
            conversation.history().add(event);
            conversation.subscribers().forEach(subscriber -> subscriber.accept(event));
        }
    }
}
