package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.conversation.PermissionDesk.StaleAnswerException;
import com.example.claimsdesk.core.error.ForbiddenException;
import com.example.claimsdesk.core.error.NotFoundException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micronaut.core.annotation.Introspected;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Delete;
import io.micronaut.http.annotation.Error;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.sse.Event;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.transaction.TransactionOperations;
import io.micronaut.transaction.annotation.Transactional;
import io.micronaut.transaction.support.TransactionSynchronization;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.hibernate.Session;
import org.reactivestreams.Publisher;

/**
 * Chat with the agent about a claim: open (or join) the claim's conversation, read its server-sent event stream, post
 * messages, stop the agent's running turn, answer the agent's permission requests, close it. The person acting is
 * always the authenticated principal. The core's {@code ChatService} decides everything; this translates HTTP, its
 * refusals included: a claim the person may not see is a 403 with a text body, a missing claim or conversation a
 * bodiless 404.
 */
@Controller("/api/claims/{claimId}/conversation")
@ExecuteOn(TaskExecutors.BLOCKING)
class ConversationController {

    /** A message. It goes to the agent if its text mentions {@code @agent}; otherwise to the people only. */
    @Introspected
    record NewMessage(@NotBlank @Size(max = 4000) String text) {}

    @Introspected
    record Answer(@NotNull Boolean allow) {}

    private final ClaimsDeskCore core;
    private final TransactionOperations<Session> transactions;
    private final ObjectMapper json;

    ConversationController(ClaimsDeskCore core, TransactionOperations<Session> transactions, ObjectMapper json) {
        this.core = core;
        this.transactions = transactions;
        this.json = json;
    }

    @Post
    @Transactional
    Map<String, Object> open(Long claimId, Authentication authentication) {
        return Map.of("conversationId", core.chatService().open(claimId, Actors.of(authentication)).conversationId());
    }

    @Get(value = "/events", produces = MediaType.TEXT_EVENT_STREAM)
    @Transactional(readOnly = true)
    HttpResponse<Publisher<Event<String>>> events(Long claimId, Authentication authentication) {
        var actor = Actors.of(authentication);
        return HttpResponse.ok(SseStream.open(json, stream -> core.chatService().stream(claimId, actor, stream)));
    }

    @Post("/messages")
    @Transactional(readOnly = true)
    HttpResponse<Void> send(Long claimId, @Valid @Body NewMessage message, Authentication authentication) {
        core.chatService().send(claimId, Actors.of(authentication), message.text());
        return HttpResponse.accepted();
    }

    /** Stops the agent's running turn; it ends "cancelled" on the stream. Turns waiting behind it run next. */
    @Post("/cancel")
    @Transactional(readOnly = true)
    HttpResponse<Void> cancel(Long claimId, Authentication authentication) {
        core.chatService().cancel(claimId, Actors.of(authentication));
        return HttpResponse.accepted();
    }

    /** The answer is recorded in this transaction; everyone, the agent included, hears it once it has committed. */
    @Post("/permissions/{requestId}")
    @Transactional
    HttpResponse<Void> answer(Long claimId, String requestId, @Valid @Body Answer answer, Authentication authentication) {
        Runnable tellEveryone = core.chatService().answer(claimId, requestId, answer.allow(), Actors.of(authentication));
        transactions
            .findTransactionStatus()
            .orElseThrow()
            .registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        tellEveryone.run();
                    }
                }
            );
        return HttpResponse.noContent();
    }

    @Delete
    @Transactional(readOnly = true)
    HttpResponse<Void> close(Long claimId, Authentication authentication) {
        core.chatService().close(claimId, Actors.of(authentication));
        return HttpResponse.noContent();
    }

    @Error(exception = NotFoundException.class)
    HttpResponse<Void> notFound() {
        return HttpResponse.notFound();
    }

    @Error(exception = ForbiddenException.class)
    HttpResponse<String> forbidden(ForbiddenException e) {
        return HttpResponse.status(HttpStatus.FORBIDDEN).contentType(MediaType.TEXT_PLAIN + ";charset=UTF-8").body(e.getMessage());
    }

    @Error(exception = IllegalArgumentException.class)
    HttpResponse<String> refused(IllegalArgumentException e) {
        return HttpResponse.badRequest(e.getMessage()).contentType(MediaType.TEXT_PLAIN + ";charset=UTF-8");
    }

    @Error(exception = StaleAnswerException.class)
    HttpResponse<Void> stale() {
        return HttpResponse.status(HttpStatus.CONFLICT);
    }
}
