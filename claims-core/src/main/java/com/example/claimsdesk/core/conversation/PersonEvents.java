package com.example.claimsdesk.core.conversation;

import com.example.claimsdesk.agent.Actor;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Each person's own server-sent event stream, {@code GET /api/me/events}, for the navbar bell and the home page:
 * {@code needs-you} for each pending request in a conversation that this person may answer (the ones already waiting
 * first, when the stream opens), and {@code settled} when a request is answered or ends. It only tells; the answer is
 * still given in the claim's conversation, where the server checks it again. The application delivers each stream
 * ({@link EventStream}).
 */
public class PersonEvents {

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

    private final Map<EventStream, Actor> streams = new ConcurrentHashMap<>();

    /**
     * Opens the person's stream: what is waiting for them now, then each change as it happens.
     *
     * @return what the application calls when the stream ends, however it ends
     */
    public Runnable subscribe(Actor actor, Supplier<List<NeedsYou>> waiting, EventStream emitter) {
        streams.put(emitter, actor);
        waiting.get().forEach(needsYou -> send(emitter, "needs-you", needsYou));
        return () -> streams.remove(emitter);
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
     * Ends every person's stream. The application calls it as it starts to close, before its web server's graceful
     * shutdown, which would otherwise wait for these open streams until its own timeout.
     */
    public void stop() {
        streams.keySet().forEach(EventStream::close);
        streams.clear();
    }

    private static void send(EventStream emitter, String event, Object data) {
        try {
            synchronized (emitter) {
                emitter.send(event, data);
            }
        } catch (Exception e) {
            emitter.fail(e);
        }
    }
}
