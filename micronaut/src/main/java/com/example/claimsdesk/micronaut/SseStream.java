package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.core.conversation.EventStream;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.micronaut.http.sse.Event;
import java.util.function.Function;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Sinks;

/**
 * The core's {@link EventStream} on Micronaut's server-sent events: each event is {@code event: <name>} and
 * {@code data: <JSON>}. Delivery only; what is sent, and to whom, is the core's.
 */
final class SseStream implements EventStream {

    private final Sinks.Many<Event<String>> sink = Sinks.many().unicast().onBackpressureBuffer();
    private final ObjectWriter json;

    private SseStream(ObjectMapper mapper) {
        this.json = mapper.writer().without(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * A new stream, subscribed to the core by {@code subscribe}; the {@code Runnable} it returns is run when the stream
     * ends, however it ends: closed by the core, by the person, or after {@link EventStream#TIMEOUT}.
     */
    static Publisher<Event<String>> open(ObjectMapper mapper, Function<EventStream, Runnable> subscribe) {
        SseStream stream = new SseStream(mapper);
        Runnable ended = subscribe.apply(stream);
        return stream.sink.asFlux().take(TIMEOUT).doFinally(signal -> ended.run());
    }

    @Override
    public synchronized void send(String name, Object data) throws Exception {
        Sinks.EmitResult result = sink.tryEmitNext(Event.of(json.writeValueAsString(data)).name(name));
        if (result.isFailure()) {
            throw new IllegalStateException("The event stream is closed: " + result);
        }
    }

    @Override
    public synchronized void close() {
        sink.tryEmitComplete();
    }

    @Override
    public synchronized void fail(Throwable error) {
        sink.tryEmitError(error);
    }
}
