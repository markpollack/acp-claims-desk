package com.example.claimsdesk.web.sse;

import com.example.claimsdesk.core.conversation.EventStream;
import java.util.function.Function;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The core's {@link EventStream} on Spring MVC's {@link SseEmitter}: each event is {@code event: <name>} and
 * {@code data: <JSON>}. Delivery only; what is sent, and to whom, is the core's.
 */
public final class SseStream implements EventStream {

    private final SseEmitter emitter = new SseEmitter(TIMEOUT.toMillis());

    private SseStream() {}

    /**
     * A new stream, subscribed to the core by {@code subscribe}; the {@code Runnable} it returns is run when the stream
     * ends, however it ends.
     */
    public static SseEmitter open(Function<EventStream, Runnable> subscribe) {
        SseStream stream = new SseStream();
        Runnable[] ended = { () -> {} };
        stream.emitter.onCompletion(() -> ended[0].run());
        stream.emitter.onTimeout(() -> ended[0].run());
        stream.emitter.onError(e -> ended[0].run());
        ended[0] = subscribe.apply(stream);
        return stream.emitter;
    }

    @Override
    public void send(String name, Object data) throws Exception {
        emitter.send(SseEmitter.event().name(name).data(data));
    }

    @Override
    public void close() {
        emitter.complete();
    }

    @Override
    public void fail(Throwable error) {
        emitter.completeWithError(error);
    }
}
