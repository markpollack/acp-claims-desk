package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.conversation.EventStream;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServerResponse;
import jakarta.inject.Singleton;
import jakarta.ws.rs.sse.Sse;
import jakarta.ws.rs.sse.SseEventSink;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * The core's {@link EventStream} on Quarkus REST's server-sent events: each event is {@code event: <name>} and
 * {@code data: <JSON>}. Delivery only; what is sent, and to whom, is the core's. The stream ends after
 * {@link EventStream#TIMEOUT}, when the person closes it, or when the core closes it.
 */
@Singleton
class SseStream {

    private final ObjectWriter json;
    private final Vertx vertx;

    SseStream(ObjectMapper mapper, Vertx vertx) {
        this.json = mapper.writer().without(SerializationFeature.INDENT_OUTPUT);
        this.vertx = vertx;
    }

    /**
     * Opens a stream on the sink, subscribed to the core by {@code subscribe}; the {@code Runnable} it returns is run
     * once when the stream ends, however it ends.
     */
    void open(SseEventSink sink, Sse sse, HttpServerResponse response, Function<EventStream, Runnable> subscribe) {
        AtomicBoolean ended = new AtomicBoolean();
        AtomicReference<Runnable> unsubscribe = new AtomicReference<>();
        Runnable end = () -> {
            ended.set(true);
            Runnable once = unsubscribe.getAndSet(null);
            if (once != null) {
                once.run();
            }
        };
        EventStream stream = new EventStream() {
            @Override
            public void send(String name, Object data) throws Exception {
                if (sink.isClosed()) {
                    throw new IllegalStateException("The stream is closed");
                }
                sink.send(sse.newEventBuilder().name(name).data(json.writeValueAsString(data)).build());
            }

            @Override
            public void close() {
                sink.close();
                end.run();
            }

            @Override
            public void fail(Throwable error) {
                close();
            }
        };
        response.closeHandler(v -> end.run());
        long timer = vertx.setTimer(EventStream.TIMEOUT.toMillis(), id -> stream.close());
        response.endHandler(v -> {
            vertx.cancelTimer(timer);
            end.run();
        });
        unsubscribe.set(subscribe.apply(stream));
        if (ended.get()) {
            end.run();
        }
    }
}
