package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.security.Actors;
import com.example.claimsdesk.web.sse.SseStream;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * {@code GET /api/me/events}: the person's own server-sent event stream, for the navbar bell and the home page (the
 * core's {@code PersonEvents}): {@code needs-you} for each pending request they may answer (those already waiting
 * first), {@code settled} when one is no longer waiting.
 */
@RestController
public class PersonEventsResource {

    private final ClaimsDeskCore core;

    public PersonEventsResource(ClaimsDeskCore core) {
        this.core = core;
    }

    @GetMapping(path = "/api/me/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(Authentication authentication) {
        Actor actor = Actors.of(authentication);
        return SseStream.open(stream -> core.personEvents().subscribe(actor, () -> core.permissionDesk().needsYou(actor), stream));
    }
}
