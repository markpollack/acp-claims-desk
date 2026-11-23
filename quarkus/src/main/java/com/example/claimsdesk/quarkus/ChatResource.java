package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.quarkus.Claims.Claim;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.sse.Sse;
import jakarta.ws.rs.sse.SseEventSink;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Chat with the agent about a claim, the same contract as the Spring Boot app: open (or join) the claim's
 * conversation, read its server-sent event stream, post messages, close it. The person acting is always the
 * authenticated principal.
 */
@Path("/api/claims/{claimId}/conversation")
@RolesAllowed({ "adjuster", "supervisor" })
public class ChatResource {

    public record NewMessage(String text) {}

    private final Chat chat;
    private final SecurityIdentity identity;
    private final ObjectMapper json;

    ChatResource(Chat chat, SecurityIdentity identity, ObjectMapper json) {
        this.chat = chat;
        this.identity = identity;
        this.json = json;
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> open(@PathParam("claimId") long claimId) {
        Actor actor = actor();
        return Map.of("sessionId", chat.open(Claims.claim(claimId, actor), actor));
    }

    @GET
    @Path("/events")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    public void events(@PathParam("claimId") long claimId, @Context SseEventSink sink, @Context Sse sse) {
        Claim claim = Claims.claim(claimId, actor());
        AtomicReference<Runnable> unsubscribe = new AtomicReference<>(() -> {});
        unsubscribe.set(
            chat.subscribe(claim, event -> {
                if (event == Chat.END || sink.isClosed()) {
                    unsubscribe.get().run();
                    sink.close();
                    return;
                }
                sink.send(sse.newEventBuilder().name(event.name()).data(String.class, write(event.data())).build());
            })
        );
    }

    @POST
    @Path("/messages")
    public Response send(@PathParam("claimId") long claimId, NewMessage message) {
        Actor actor = actor();
        if (message == null || message.text() == null || message.text().isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST).build();
        }
        chat.send(Claims.claim(claimId, actor), actor, message.text());
        return Response.accepted().build();
    }

    @DELETE
    public Response close(@PathParam("claimId") long claimId) {
        chat.close(Claims.claim(claimId, actor()));
        return Response.noContent().build();
    }

    /** The actor from Quarkus's authenticated identity: its name, and each role as {@code ROLE_<ROLE>}. */
    private Actor actor() {
        return Actor.of(
            identity.getPrincipal().getName(),
            identity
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
