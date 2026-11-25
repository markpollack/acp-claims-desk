package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.conversation.PersonEvents;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.sse.Event;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.authentication.Authentication;
import org.reactivestreams.Publisher;

/**
 * {@code GET /api/me/events}: the person's own server-sent event stream, for the navbar bell and the home page
 * ({@link PersonEvents}): {@code needs-you} for each pending request they may answer (those already waiting first),
 * {@code settled} when one is no longer waiting.
 */
@Controller("/api/me/events")
@ExecuteOn(TaskExecutors.BLOCKING)
class PersonEventsController {

    private final ClaimsDeskCore core;
    private final ObjectMapper json;

    PersonEventsController(ClaimsDeskCore core, ObjectMapper json) {
        this.core = core;
        this.json = json;
    }

    @Get(produces = MediaType.TEXT_EVENT_STREAM)
    HttpResponse<Publisher<Event<String>>> events(Authentication authentication) {
        Actor actor = Actors.of(authentication);
        return HttpResponse.ok(
            SseStream.open(json, stream -> core.personEvents().subscribe(actor, () -> core.permissionDesk().needsYou(actor), stream))
        );
    }
}
