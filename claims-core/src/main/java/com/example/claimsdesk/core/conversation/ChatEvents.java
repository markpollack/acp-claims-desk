package com.example.claimsdesk.core.conversation;

import com.agentclientprotocol.sdk.spec.AcpSchema.AgentMessageChunk;
import com.agentclientprotocol.sdk.spec.AcpSchema.SessionNotification;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCall;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallUpdateNotification;
import com.example.claimsdesk.agent.Actor;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The server-sent event streams of the open conversations, by ACP session: what the people said, each with its
 * sender, the agent's answer as it arrives, its tool calls and permission requests, notes added to the claim's
 * timeline, the end of each turn, and who joined or left. Every event carries the server's time ({@code at}), so the
 * page can place it among the claim's timeline notes. Someone who joins later gets the conversation so far first.
 *
 * <p>Each stream belongs to one person, the authenticated principal who opened it, so the server knows who is here: a
 * person joins with their first open stream and leaves when their last one ends. The application delivers each stream
 * ({@link EventStream}); everything else is here.
 */
public class ChatEvents {

    private static final Logger LOG = LoggerFactory.getLogger(ChatEvents.class);

    /** What a person said; {@code toAgent} false when it was for the people only, and started no agent turn. */
    public record Said(String login, String text, boolean toAgent) {}

    public record Message(String text) {}

    public record Tool(String id, String title, String kind, String status) {}

    /**
     * A permission request, or what became of it: {@code pending} (with an id to answer and the content it would
     * write), {@code refused} by the server, {@code allowed} or {@code rejected} by a person, {@code expired}, or
     * {@code cancelled} because its turn was stopped. Its {@code kind} is {@code write} (the agent CLI's draft write:
     * anyone who may see the claim answers) or {@code approval} (the agent asks a person to approve {@code amount}:
     * only {@code requiredRole} answers, which the server works out from the amount).
     */
    public record Permission(
        @Nullable String id,
        @Nullable String title,
        @Nullable String content,
        String status,
        @Nullable String by,
        String kind,
        @Nullable String amount,
        @Nullable String requiredRole
    ) {}

    public record Note(Long id, String kind, String author) {}

    /** The end of a turn, with the agent's stop reason: {@code end_turn}, or {@code cancelled} for a stopped turn. */
    public record Done(String stopReason) {}

    public record Failed(String message) {}

    public record Open(String sessionId) {}

    /** A person in the conversation: their login and their role on the claim ({@code adjuster} or {@code supervisor}). */
    public record Person(String login, String role) {}

    /** Someone joined or left; {@code here} is everyone whose stream is open now. */
    public record Presence(String login, List<Person> here) {}

    /** What the stream sends: the event's own fields and the server's time it happened. */
    public record Stamped(Instant at, @JsonUnwrapped Object data) {}

    private record Event(String name, Stamped data) {}

    private final Map<String, Map<EventStream, Person>> streams = new ConcurrentHashMap<>();
    private final Map<String, List<Event>> history = new ConcurrentHashMap<>();

    /**
     * Opens a stream of the conversation for this person: the conversation so far, then each event as it happens.
     *
     * @return what the application calls when the stream ends, however it ends
     */
    public Runnable subscribe(String sessionId, Actor actor, EventStream emitter) {
        Person person = new Person(actor.login(), actor.isSupervisor() ? "supervisor" : "adjuster");
        Map<EventStream, Person> subscribers = streams.computeIfAbsent(sessionId, id -> new ConcurrentHashMap<>());
        send(emitter, "open", stamp(new Open(sessionId)));
        List<Event> past = history.computeIfAbsent(sessionId, id -> new ArrayList<>());
        synchronized (past) {
            past.forEach(event -> send(emitter, event.name(), event.data()));
            boolean joined = !subscribers.containsValue(person);
            subscribers.put(emitter, person);
            if (joined) {
                publish(sessionId, "joined", new Presence(person.login(), here(subscribers)));
            }
        }
        return () -> unsubscribe(sessionId, subscribers, emitter);
    }

    /** Who has a stream of the conversation open now, each person once, by login. */
    public List<Person> here(String sessionId) {
        return here(streams.getOrDefault(sessionId, Map.of()));
    }

    /** A session update from the agent, as the in-process ACP client receives it. */
    public void update(SessionNotification notification) {
        String sessionId = notification.sessionId();
        switch (notification.update()) {
            case AgentMessageChunk chunk when chunk.content() instanceof TextContent text -> publish(
                sessionId,
                "message",
                new Message(text.text())
            );
            case ToolCall call -> {
                LOG.info("Tool call in {}: {} {} {}", sessionId, call.title(), call.status(), call.rawInput());
                publish(
                    sessionId,
                    "tool",
                    new Tool(call.toolCallId(), call.title(), Objects.toString(call.kind(), ""), Objects.toString(call.status(), ""))
                );
            }
            case ToolCallUpdateNotification call -> {
                LOG.info("Tool call update in {}: {} {} {}", sessionId, call.toolCallId(), call.status(), call.rawInput());
                LOG.debug("Tool call output in {}: {} {} {}", sessionId, call.toolCallId(), call.rawOutput(), call.content());
                publish(
                    sessionId,
                    "tool",
                    new Tool(call.toolCallId(), call.title(), Objects.toString(call.kind(), ""), Objects.toString(call.status(), ""))
                );
            }
            default -> {
            }
        }
    }

    public void said(String sessionId, String login, String text, boolean toAgent) {
        publish(sessionId, "said", new Said(login, text, toAgent));
    }

    public void permission(String sessionId, Permission permission) {
        publish(sessionId, "permission", permission);
    }

    public void note(String sessionId, Note note) {
        publish(sessionId, "note", note);
    }

    public void done(String sessionId, String stopReason) {
        publish(sessionId, "done", new Done(stopReason));
    }

    public void failed(String sessionId, String message) {
        publish(sessionId, "failed", new Failed(message));
    }

    /** Ends the conversation's streams. */
    public void end(String sessionId) {
        history.remove(sessionId);
        Map<EventStream, Person> subscribers = streams.remove(sessionId);
        if (subscribers != null) {
            subscribers.keySet().forEach(EventStream::close);
        }
    }

    private void unsubscribe(String sessionId, Map<EventStream, Person> subscribers, EventStream emitter) {
        List<Event> past = history.get(sessionId);
        if (past == null) {
            subscribers.remove(emitter);
            return;
        }
        synchronized (past) {
            Person person = subscribers.remove(emitter);
            if (person != null && !subscribers.containsValue(person) && streams.get(sessionId) == subscribers) {
                publish(sessionId, "left", new Presence(person.login(), here(subscribers)));
            }
        }
    }

    private static List<Person> here(Map<EventStream, Person> subscribers) {
        return subscribers.values().stream().distinct().sorted(Comparator.comparing(Person::login)).toList();
    }

    private void publish(String sessionId, String event, Object data) {
        List<Event> past = history.computeIfAbsent(sessionId, id -> new ArrayList<>());
        synchronized (past) {
            Stamped stamped = stamp(data);
            past.add(new Event(event, stamped));
            streams
                .getOrDefault(sessionId, Map.of())
                .keySet()
                .forEach(emitter -> send(emitter, event, stamped));
        }
    }

    private static Stamped stamp(Object data) {
        return new Stamped(Instant.now(), data);
    }

    private static void send(EventStream emitter, String event, Stamped data) {
        try {
            emitter.send(event, data);
        } catch (Exception e) {
            emitter.fail(e);
        }
    }
}
