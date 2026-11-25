package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.conversation.PermissionDesk;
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
import io.micronaut.transaction.annotation.Transactional;
import org.reactivestreams.Publisher;

/**
 * {@code GET /api/me/events}: the person's own server-sent event stream, for the navbar bell and the home page
 * ({@link PersonEvents}): {@code needs-you} for each pending request they may answer (those already waiting first),
 * {@code settled} when one is no longer waiting.
 */
@Controller("/api/me/events")
@ExecuteOn(TaskExecutors.BLOCKING)
class PersonEventsController {

    private final PersonEvents personEvents;
    private final PermissionDesk permissionDesk;
    private final ObjectMapper json;

    PersonEventsController(PersonEvents personEvents, PermissionDesk permissionDesk, ObjectMapper json) {
        this.personEvents = personEvents;
        this.permissionDesk = permissionDesk;
        this.json = json;
    }

    @Get(produces = MediaType.TEXT_EVENT_STREAM)
    @Transactional(readOnly = true)
    HttpResponse<Publisher<Event<String>>> events(Authentication authentication) {
        Actor actor = Actors.of(authentication);
        return HttpResponse.ok(SseStream.open(json, stream -> personEvents.subscribe(actor, () -> permissionDesk.needsYou(actor), stream)));
    }
}
