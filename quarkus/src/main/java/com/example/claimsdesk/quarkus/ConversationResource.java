package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.conversation.PermissionDesk.StaleAnswerException;
import com.example.claimsdesk.core.error.ForbiddenException;
import com.example.claimsdesk.core.error.NotFoundException;
import io.quarkus.narayana.jta.runtime.TransactionConfiguration;
import io.quarkus.security.identity.SecurityIdentity;
import io.vertx.core.http.HttpServerResponse;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
import java.util.Map;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/**
 * Chat with the agent about a claim: open (or join) the claim's conversation, read its server-sent event stream, post
 * messages, stop the agent's running turn, answer the agent's permission requests, end it. The person acting is always
 * the signed-in person. The core's {@code ChatService} decides everything; this translates HTTP. Its refusals are its
 * own (the HTTP contract, section 4): 403 with the reason as text, 404 and 409 without a body.
 */
@Path("/api/claims/{claimId}/conversation")
public class ConversationResource {

    /** A message. It goes to the agent if its text mentions {@code @agent}; otherwise to the people only. */
    public record NewMessage(@NotBlank @Size(max = 4000) String text) {}

    public record Answer(@NotNull Boolean allow) {}

    private final ClaimsDeskCore core;
    private final SecurityIdentity identity;
    private final SseStream streams;
    private final TransactionSynchronizationRegistry transactions;

    ConversationResource(ClaimsDeskCore core, SecurityIdentity identity, SseStream streams, TransactionSynchronizationRegistry transactions) {
        this.core = core;
        this.identity = identity;
        this.streams = streams;
        this.transactions = transactions;
    }

    /** Opening the claim's first conversation starts the agent CLI, inside this transaction: it may take a while. */
    @POST
    @Transactional
    @TransactionConfiguration(timeout = 300)
    public Map<String, Object> open(@PathParam("claimId") Long claimId) {
        return Map.of("conversationId", core.chatService().open(claimId, Actors.of(identity)).conversationId());
    }

    @GET
    @Path("/events")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @Transactional
    public void events(@PathParam("claimId") Long claimId, @Context SseEventSink sink, @Context Sse sse, HttpServerResponse response) {
        var actor = Actors.of(identity);
        streams.open(sink, sse, response, stream -> core.chatService().stream(claimId, actor, stream));
    }

    @POST
    @Path("/messages")
    @Transactional
    public Response send(@PathParam("claimId") Long claimId, @Valid @NotNull NewMessage message) {
        core.chatService().send(claimId, Actors.of(identity), message.text());
        return Response.accepted().build();
    }

    /** Stops the agent's running turn; it ends "cancelled" on the stream. Turns waiting behind it run next. */
    @POST
    @Path("/cancel")
    @Transactional
    public Response cancel(@PathParam("claimId") Long claimId) {
        core.chatService().cancel(claimId, Actors.of(identity));
        return Response.accepted().build();
    }

    /** The answer is recorded in this transaction; everyone, the agent included, hears it once it has committed. */
    @POST
    @Path("/permissions/{requestId}")
    @Transactional
    public Response answer(@PathParam("claimId") Long claimId, @PathParam("requestId") String requestId, @Valid @NotNull Answer answer) {
        Runnable tellEveryone = core.chatService().answer(claimId, requestId, answer.allow(), Actors.of(identity));
        transactions.registerInterposedSynchronization(
            new Synchronization() {
                @Override
                public void beforeCompletion() {}

                @Override
                public void afterCompletion(int status) {
                    if (status == Status.STATUS_COMMITTED) {
                        tellEveryone.run();
                    }
                }
            }
        );
        return Response.noContent().build();
    }

    @DELETE
    @Transactional
    public Response close(@PathParam("claimId") Long claimId) {
        core.chatService().close(claimId, Actors.of(identity));
        return Response.noContent().build();
    }

    @ServerExceptionMapper
    Response notFound(NotFoundException e) {
        return Response.status(404).build();
    }

    @ServerExceptionMapper
    Response forbidden(ForbiddenException e) {
        return text(403, e.getMessage());
    }

    @ServerExceptionMapper
    Response refused(IllegalArgumentException e) {
        return text(400, e.getMessage());
    }

    @ServerExceptionMapper
    Response stale(StaleAnswerException e) {
        return Response.status(409).build();
    }

    private static Response text(int status, String body) {
        return Response.status(status).type("text/plain;charset=UTF-8").entity(body).build();
    }
}
