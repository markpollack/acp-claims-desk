package com.example.claimsdesk.service;

import com.example.claimsdesk.agent.Actor;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Each person's own server-sent event stream, {@code GET /api/me/events}, for the navbar bell and the home page:
 * {@code needs-you} for each pending request in a conversation that this person may answer (the ones already waiting
 * first, when the stream opens), and {@code settled} when a request is answered or ends. It only tells; the answer is
 * still given in the claim's conversation, where the server checks it again.
 */
@Component
public class PersonEvents {

    private static final Duration STREAM_TIMEOUT = Duration.ofMinutes(30);

    /** A request this person may answer: when it was asked, on which claim, and what it asks. */
    public record NeedsYou(
        Instant at,
        Long claimId,
        String claimNumber,
        String requestId,
        String title,
        @Nullable String amount,
        String kind
    ) {}

    /** The request is no longer waiting: it was answered, it expired, or its conversation ended. */
    public record Settled(Instant at, String requestId) {}

    private final Map<SseEmitter, Actor> streams = new ConcurrentHashMap<>();

    /** Opens the person's stream: what is waiting for them now, then each change as it happens. */
    public SseEmitter subscribe(Actor actor, Supplier<List<NeedsYou>> waiting) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT.toMillis());
        emitter.onCompletion(() -> streams.remove(emitter));
        emitter.onTimeout(() -> streams.remove(emitter));
        emitter.onError(e -> streams.remove(emitter));
        streams.put(emitter, actor);
        waiting.get().forEach(needsYou -> send(emitter, "needs-you", needsYou));
        return emitter;
    }

    /** Tells each person with a stream open who may answer the request. */
    void needsYou(NeedsYou needsYou, Predicate<Actor> mayAnswer) {
        streams.forEach((emitter, actor) -> {
            if (mayAnswer.test(actor)) {
                send(emitter, "needs-you", needsYou);
            }
        });
    }

    /** Tells everyone the request is no longer waiting; a page that never showed it ignores it. */
    void settled(String requestId) {
        Settled settled = new Settled(Instant.now(), requestId);
        streams.keySet().forEach(emitter -> send(emitter, "settled", settled));
    }

    /**
     * Ends every person's stream as the application starts to close, before the web server's graceful shutdown, which
     * would otherwise wait for these open streams until its own timeout.
     */
    @EventListener(ContextClosedEvent.class)
    void stop() {
        streams.keySet().forEach(SseEmitter::complete);
        streams.clear();
    }

    private static void send(SseEmitter emitter, String event, Object data) {
        try {
            synchronized (emitter) {
                emitter.send(SseEmitter.event().name(event).data(data));
            }
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
    }
}
