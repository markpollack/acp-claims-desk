package com.example.claimsdesk.core.conversation;

import java.time.Duration;

/**
 * One open server-sent event stream to one person, as the application delivers it (Spring's {@code SseEmitter},
 * Quarkus's {@code SseEventSink}, Micronaut's {@code Publisher<Event>}). The core decides what is sent and to whom;
 * the application only writes each event as {@code event: <name>} and {@code data: <the object as JSON>}.
 *
 * <p>When the stream ends (the person closes it, it times out after {@link #TIMEOUT}, or a send fails), the
 * application calls the {@code Runnable} the core gave it when the stream was opened, so the core knows who left.
 */
public interface EventStream {
    /** How long a stream stays open; the page reconnects after. The same in every application. */
    Duration TIMEOUT = Duration.ofMinutes(30);

    /**
     * Sends one event.
     *
     * @throws Exception if the stream can no longer be written; the core then calls {@link #fail(Throwable)}
     */
    void send(String name, Object data) throws Exception;

    /** Ends the stream normally. */
    void close();

    /** Ends the stream after a failed send. */
    void fail(Throwable error);
}
