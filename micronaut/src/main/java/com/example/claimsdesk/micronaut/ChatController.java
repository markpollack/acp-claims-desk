package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.micronaut.Claims.Claim;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Delete;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.sse.Event;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.annotation.Secured;
import io.micronaut.security.authentication.Authentication;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Map;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Sinks;

/**
 * Chat with the agent about a claim, the same contract as the Spring Boot app: open (or join) the claim's
 * conversation, read its server-sent event stream, post messages, close it. The person acting is always the
 * authenticated principal.
 */
@Controller("/api/claims/{claimId}/conversation")
@Secured({ "adjuster", "supervisor" })
@ExecuteOn(TaskExecutors.BLOCKING)
class ChatController {

    record NewMessage(String text) {}

    private final Chat chat;
    private final ObjectMapper json = new ObjectMapper();

    ChatController(Chat chat) {
        this.chat = chat;
    }

    @Post
    Map<String, Object> open(long claimId, Authentication authentication) {
        Actor actor = actor(authentication);
        return Map.of("sessionId", chat.open(Claims.claim(claimId, actor), actor));
    }

    @Get(value = "/events", produces = MediaType.TEXT_EVENT_STREAM)
    Publisher<Event<String>> events(long claimId, Authentication authentication) {
        Claim claim = Claims.claim(claimId, actor(authentication));
        Sinks.Many<Event<String>> stream = Sinks.many().unicast().onBackpressureBuffer();
        Runnable unsubscribe = chat.subscribe(claim, event -> {
            if (event == Chat.END) {
                stream.tryEmitComplete();
            } else {
                stream.tryEmitNext(Event.of(write(event.data())).name(event.name()));
            }
        });
        return stream.asFlux().doFinally(signal -> unsubscribe.run());
    }

    @Post("/messages")
    HttpResponse<Void> send(long claimId, @Body NewMessage message, Authentication authentication) {
        Actor actor = actor(authentication);
        if (message.text() == null || message.text().isBlank()) {
            return HttpResponse.status(HttpStatus.BAD_REQUEST);
        }
        chat.send(Claims.claim(claimId, actor), actor, message.text());
        return HttpResponse.accepted();
    }

    @Delete
    HttpResponse<Void> close(long claimId, Authentication authentication) {
        chat.close(Claims.claim(claimId, actor(authentication)));
        return HttpResponse.noContent();
    }

    /** The actor from Micronaut's authentication: its name, and each role as {@code ROLE_<ROLE>}. */
    private static Actor actor(Authentication authentication) {
        return Actor.of(
            authentication.getName(),
            authentication
                .getRoles()
                .stream()
                .map(role -> "ROLE_" + role.toUpperCase(Locale.ROOT))
                .toList()
        );
    }

    private String write(Object data) {
        try {
            return json.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }
}
