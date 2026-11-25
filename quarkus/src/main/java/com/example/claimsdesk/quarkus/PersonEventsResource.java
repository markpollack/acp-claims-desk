package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.ClaimsDeskCore;
import io.quarkus.security.identity.SecurityIdentity;
import io.vertx.core.http.HttpServerResponse;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.sse.Sse;
import jakarta.ws.rs.sse.SseEventSink;

/**
 * {@code GET /api/me/events}: the signed-in person's own server-sent event stream, for the navbar bell and the home
 * page: {@code needs-you} for each pending request they may answer (those already waiting first), {@code settled}
 * when one is no longer waiting. The core's {@code PersonEvents} decides.
 */
@Path("/api/me/events")
public class PersonEventsResource {

    private final ClaimsDeskCore core;
    private final SecurityIdentity identity;
    private final SseStream streams;

    PersonEventsResource(ClaimsDeskCore core, SecurityIdentity identity, SseStream streams) {
        this.core = core;
        this.identity = identity;
        this.streams = streams;
    }

    @GET
    @Produces(MediaType.SERVER_SENT_EVENTS)
    public void events(@Context SseEventSink sink, @Context Sse sse, HttpServerResponse response) {
        var actor = Actors.of(identity);
        streams.open(sink, sse, response, stream -> core.personEvents().subscribe(actor, () -> core.permissionDesk().needsYou(actor), stream));
    }
}
