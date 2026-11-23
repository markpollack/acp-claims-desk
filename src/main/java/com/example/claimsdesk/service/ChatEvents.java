package com.example.claimsdesk.service;

import com.agentclientprotocol.sdk.spec.AcpSchema.AgentMessageChunk;
import com.agentclientprotocol.sdk.spec.AcpSchema.SessionNotification;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCall;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallUpdateNotification;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The server-sent event streams of the open conversations, by ACP session: what the people said, each with its
 * sender, the agent's answer as it arrives, its tool calls and permission requests, notes added to the claim's
 * timeline, and the end of each turn. Someone who joins later gets the conversation so far first.
 */
@Component
public class ChatEvents {

    private static final Logger LOG = LoggerFactory.getLogger(ChatEvents.class);
    private static final Duration STREAM_TIMEOUT = Duration.ofMinutes(30);

    public record Said(String login, String text) {}

    public record Message(String text) {}

    public record Tool(String id, String title, String kind, String status) {}

    /**
     * A permission request, or what became of it: {@code pending} (with an id to answer and the content it would
     * write), {@code refused} by the server, {@code allowed} or {@code rejected} by a person, or {@code expired}.
     */
    public record Permission(@Nullable String id, @Nullable String title, @Nullable String content, String status, @Nullable String by) {}

    public record Note(Long id, String kind, String author) {}

    public record Done(String stopReason) {}

    public record Failed(String message) {}

    private record Event(String name, Object data) {}

    private final Map<String, Set<SseEmitter>> streams = new ConcurrentHashMap<>();
    private final Map<String, List<Event>> history = new ConcurrentHashMap<>();

    public SseEmitter subscribe(String sessionId) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT.toMillis());
        Set<SseEmitter> subscribers = streams.computeIfAbsent(sessionId, id -> ConcurrentHashMap.newKeySet());
        emitter.onCompletion(() -> subscribers.remove(emitter));
        emitter.onTimeout(() -> subscribers.remove(emitter));
        emitter.onError(e -> subscribers.remove(emitter));
        send(emitter, "open", Map.of("sessionId", sessionId));
        List<Event> past = history.computeIfAbsent(sessionId, id -> new ArrayList<>());
        synchronized (past) {
            past.forEach(event -> send(emitter, event.name(), event.data()));
            subscribers.add(emitter);
        }
        return emitter;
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

    public void said(String sessionId, String login, String text) {
        publish(sessionId, "said", new Said(login, text));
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
        Set<SseEmitter> subscribers = streams.remove(sessionId);
        if (subscribers != null) {
            subscribers.forEach(SseEmitter::complete);
        }
    }

    private void publish(String sessionId, String event, Object data) {
        List<Event> past = history.computeIfAbsent(sessionId, id -> new ArrayList<>());
        synchronized (past) {
            past.add(new Event(event, data));
            streams.getOrDefault(sessionId, Set.of()).forEach(emitter -> send(emitter, event, data));
        }
    }

    private static void send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
    }
}
