package com.example.claimsdesk.service;

import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionCancelled;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallContentBlock;
import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.agent.ClaimsMeta;
import com.example.claimsdesk.agent.WorkingDirectory;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.enumeration.NoteKind;
import com.example.claimsdesk.repository.ClaimRepository;
import com.example.claimsdesk.security.ClaimAccess;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * The agent's permission requests, each its own decision by one person in the conversation.
 *
 * <p>The server decides first. Two kinds of request can be answered; anything else is refused before anyone is asked,
 * whatever they would have clicked:
 *
 * <ul>
 * <li>{@code write}: Claude Code's Write of the conversation's decision draft ({@link WorkingDirectory#DRAFT}). The
 * first answer from someone who may see the claim decides it.
 * <li>{@code approval}: the agent class asks a person to approve an amount on the conversation's claim
 * ({@link ClaimsMeta#APPROVAL}). The amount is a proposal. The server works out who may answer from the amount (a
 * supervisor above the adjuster's limit, else an adjuster) and refuses anyone else. An "approve" is recorded through
 * {@link ClaimDecisionService#approve}, under the answering person's own login, which checks their authority, the
 * claim's state and the payable maximum. Only once the decision is recorded does the agent hear the answer. If the
 * service refuses, the request stays pending and the agent hears nothing.
 * </ul>
 *
 * <p>Each pending request is shown in the conversation with "Yes, once" and "No", never an "always" option, and on the
 * personal stream of each person who may answer it ({@link PersonEvents}). A second answer, or an answer for another
 * conversation, is refused.
 */
@Component
public class PermissionDesk {

    private static final Logger LOG = LoggerFactory.getLogger(PermissionDesk.class);

    public static final String WRITE = "write";
    public static final String APPROVAL = "approval";
    public static final String SUPERVISOR = "supervisor";
    public static final String ADJUSTER = "adjuster";

    /**
     * A request waiting for a person: what it asks (for a write, the content it would write; for an approval, the
     * amount and the role that may answer), the two options offered, and when it was asked.
     */
    record Pending(
        String id,
        Long claimId,
        String claimNumber,
        String sessionId,
        String kind,
        String title,
        @Nullable String content,
        @Nullable BigDecimal amount,
        @Nullable String requiredRole,
        String allowOnce,
        String rejectOnce,
        Instant at,
        CompletableFuture<RequestPermissionResponse> answer
    ) {
        Asked asked() {
            return new Asked(id, claimId, claimNumber, kind, title, amount == null ? null : amount.toPlainString(), requiredRole, at);
        }
    }

    /** A pending request as the home page and the personal stream show it. Read only; it answers nothing. */
    public record Asked(
        String requestId,
        Long claimId,
        String claimNumber,
        String kind,
        String title,
        @Nullable String amount,
        @Nullable String requiredRole,
        Instant at
    ) {
        /** Whether the actor holds the role the request needs; seeing the claim is checked separately. */
        public boolean roleAllows(Actor actor) {
            if (SUPERVISOR.equals(requiredRole)) {
                return actor.isSupervisor();
            }
            if (ADJUSTER.equals(requiredRole)) {
                return actor.isAdjuster() || actor.isSupervisor();
            }
            return true;
        }
    }

    /** A draft write a person allowed: what was allowed, and by whom. */
    public record AllowedDraft(String content, String allowedBy) {}

    /**
     * The open conversations, by ACP session: their claim and working directory, and what to do before an approval
     * request is shown (add the allowed draft to the claim's timeline, so the thread reads draft, then request).
     */
    private record Conversation(Long claimId, String claimNumber, Path workingDirectory, Runnable beforeApproval) {}

    private final ChatEvents events;
    private final PersonEvents personEvents;
    private final ClaimDecisionService decisions;
    private final ClaimAccess claimAccess;
    private final ClaimRepository claimRepository;
    private final ClaimsAgentProperties properties;
    private final Map<String, Conversation> conversations = new ConcurrentHashMap<>();
    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final Map<String, AllowedDraft> allowed = new ConcurrentHashMap<>();

    public PermissionDesk(
        ChatEvents events,
        PersonEvents personEvents,
        ClaimDecisionService decisions,
        ClaimAccess claimAccess,
        ClaimRepository claimRepository,
        ClaimsAgentProperties properties
    ) {
        this.events = events;
        this.personEvents = personEvents;
        this.decisions = decisions;
        this.claimAccess = claimAccess;
        this.claimRepository = claimRepository;
        this.properties = properties;
    }

    void opened(String sessionId, Long claimId, String claimNumber, Path workingDirectory, Runnable beforeApproval) {
        conversations.put(sessionId, new Conversation(claimId, claimNumber, workingDirectory, beforeApproval));
    }

    /** The conversation ended: its requests still waiting end too, unanswered. */
    void closed(String sessionId) {
        conversations.remove(sessionId);
        allowed.remove(sessionId);
        pending
            .values()
            .stream()
            .filter(p -> p.sessionId().equals(sessionId))
            .forEach(p -> {
                synchronized (p) {
                    if (pending.remove(p.id(), p)) {
                        personEvents.settled(p.id());
                        p.answer().complete(new RequestPermissionResponse(new PermissionCancelled()));
                    }
                }
            });
    }

    /** Called by the in-process ACP client when the agent asks permission; waits until a person answers. */
    public RequestPermissionResponse ask(RequestPermissionRequest request) {
        String sessionId = request.sessionId();
        Conversation conversation = conversations.get(sessionId);
        String allowOnce = optionId(request, PermissionOptionKind.ALLOW_ONCE);
        String rejectOnce = optionId(request, PermissionOptionKind.REJECT_ONCE);
        ClaimsMeta.Approval approval = ClaimsMeta.approval(request.meta());
        if (approval != null) {
            return askApproval(request, approval, conversation, allowOnce, rejectOnce);
        }
        String title = String.valueOf(request.toolCall().title());
        String content = conversation == null ? null : draftContent(request, conversation.workingDirectory());
        if (content == null || allowOnce == null || rejectOnce == null) {
            return refused(sessionId, title, WRITE, null, rejectOnce);
        }
        Pending asked = new Pending(
            UUID.randomUUID().toString(),
            conversation.claimId(),
            conversation.claimNumber(),
            sessionId,
            WRITE,
            title,
            content,
            null,
            null,
            allowOnce,
            rejectOnce,
            Instant.now(),
            new CompletableFuture<>()
        );
        return await(asked);
    }

    /**
     * The agent asks a person to approve an amount. The server checks it is this conversation's claim and a whole
     * amount, and decides who may answer from the amount; the title shown is the server's own. The amount is checked
     * again, against the payable maximum, when someone approves.
     */
    private RequestPermissionResponse askApproval(
        RequestPermissionRequest request,
        ClaimsMeta.Approval approval,
        @Nullable Conversation conversation,
        @Nullable String allowOnce,
        @Nullable String rejectOnce
    ) {
        String sessionId = request.sessionId();
        if (
            conversation == null ||
            !conversation.claimNumber().equals(approval.claimNumber()) ||
            !approval.amount().matches("\\d{1,12}") ||
            allowOnce == null ||
            rejectOnce == null
        ) {
            return refused(sessionId, String.valueOf(request.toolCall().title()), APPROVAL, null, rejectOnce);
        }
        try {
            conversation.beforeApproval().run();
        } catch (RuntimeException e) {
            LOG.warn("Could not record the allowed draft in {} before the approval request", sessionId, e);
        }
        BigDecimal amount = new BigDecimal(approval.amount());
        String requiredRole = amount.compareTo(properties.adjusterLimit()) > 0 ? SUPERVISOR : ADJUSTER;
        Pending asked = new Pending(
            UUID.randomUUID().toString(),
            conversation.claimId(),
            conversation.claimNumber(),
            sessionId,
            APPROVAL,
            "Approve $" + "%,.0f".formatted(amount) + " for " + conversation.claimNumber() + "?",
            description(request),
            amount,
            requiredRole,
            allowOnce,
            rejectOnce,
            Instant.now(),
            new CompletableFuture<>()
        );
        return await(asked);
    }

    /** Shows the request as pending to everyone in the conversation and to each person who may answer it, and waits. */
    private RequestPermissionResponse await(Pending asked) {
        pending.put(asked.id(), asked);
        events.permission(asked.sessionId(), permission(asked, asked.title(), asked.content(), "pending", null));
        Optional<Claim> claim = claimRepository.findOneWithToOneRelationships(asked.claimId());
        claim.ifPresent(c ->
            personEvents.needsYou(needsYou(asked.asked()), actor -> claimAccess.canSee(c, actor) && asked.asked().roleAllows(actor))
        );
        try {
            return asked.answer().get(properties.permissionTimeout().toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException | ExecutionException e) {
            synchronized (asked) {
                if (!asked.answer().isDone()) {
                    pending.remove(asked.id(), asked);
                    events.permission(asked.sessionId(), permission(asked, asked.title(), null, "expired", null));
                    personEvents.settled(asked.id());
                    return new RequestPermissionResponse(new PermissionCancelled());
                }
            }
            return asked.answer().join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new RequestPermissionResponse(new PermissionCancelled());
        } finally {
            if (pending.remove(asked.id(), asked)) {
                personEvents.settled(asked.id());
            }
        }
    }

    /**
     * One person's answer to one pending request of the claim's conversation. The caller has already checked that the
     * person may see the claim. For an approval the person must hold the required role, and an "approve" is recorded
     * through {@link ClaimDecisionService#approve} under their own login before the agent hears it; if either check
     * refuses, the request stays pending. The answer goes back to the agent with its sender in {@code _meta}.
     *
     * @throws AccessDeniedException if the person may not answer this approval, or the service refuses their authority
     * @throws IllegalArgumentException if the service refuses the amount or the claim's state
     */
    void answer(Long claimId, String requestId, boolean allow, Actor actor) {
        Pending request = pending.get(requestId);
        if (request == null || !request.claimId().equals(claimId)) {
            throw new StaleAnswerException();
        }
        if (!request.asked().roleAllows(actor)) {
            throw new AccessDeniedException("Only a " + request.requiredRole() + " can answer this approval");
        }
        synchronized (request) {
            if (pending.get(requestId) != request) {
                throw new StaleAnswerException();
            }
            if (allow && APPROVAL.equals(request.kind())) {
                decisions.approve(claimId, request.amount(), actor);
                showRecordedDecision(request, actor);
            }
            pending.remove(requestId, request);
            if (allow && WRITE.equals(request.kind())) {
                allowed.put(request.sessionId(), new AllowedDraft(request.content(), actor.login()));
            }
            events.permission(request.sessionId(), permission(request, null, null, allow ? "allowed" : "rejected", actor.login()));
            personEvents.settled(requestId);
            request.answer().complete(answer(allow ? request.allowOnce() : request.rejectOnce(), actor));
        }
    }

    /** The pending requests, oldest first. Read only: it decides nothing and answers nothing. */
    public List<Asked> pending() {
        return pending.values().stream().map(Pending::asked).sorted(Comparator.comparing(Asked::at)).toList();
    }

    /** The pending requests this person may answer: they may see the claim and hold the role it needs. */
    public List<PersonEvents.NeedsYou> needsYou(Actor actor) {
        return pending()
            .stream()
            .filter(asked -> asked.roleAllows(actor))
            .filter(asked ->
                claimRepository
                    .findOneWithToOneRelationships(asked.claimId())
                    .filter(claim -> claimAccess.canSee(claim, actor))
                    .isPresent()
            )
            .map(PermissionDesk::needsYou)
            .toList();
    }

    /** The draft write allowed in this conversation since the last call, if any. */
    Optional<AllowedDraft> takeAllowedDraft(String sessionId) {
        return Optional.ofNullable(allowed.remove(sessionId));
    }

    /** Shows in the conversation the decision note the service has just recorded, before the agent hears the answer. */
    private void showRecordedDecision(Pending request, Actor actor) {
        decisions
            .timeline(request.claimId(), actor)
            .stream()
            .filter(note -> note.getKind() == NoteKind.DECISION)
            .reduce((first, second) -> second)
            .ifPresent(note ->
                events.note(request.sessionId(), new ChatEvents.Note(note.getId(), note.getKind().name(), note.getAuthor()))
            );
    }

    /** Refused by the server before anyone is asked: the agent gets "reject", from nobody. */
    private RequestPermissionResponse refused(
        String sessionId,
        String title,
        String kind,
        @Nullable String amount,
        @Nullable String rejectOnce
    ) {
        LOG.info("Permission refused by the server in {}: {}", sessionId, title);
        events.permission(sessionId, new ChatEvents.Permission(null, title, null, "refused", "server", kind, amount, null));
        return answer(rejectOnce, null);
    }

    private static ChatEvents.Permission permission(
        Pending request,
        @Nullable String title,
        @Nullable String content,
        String status,
        @Nullable String by
    ) {
        return new ChatEvents.Permission(
            request.id(),
            title,
            content,
            status,
            by,
            request.kind(),
            request.amount() == null ? null : request.amount().toPlainString(),
            request.requiredRole()
        );
    }

    private static PersonEvents.NeedsYou needsYou(Asked asked) {
        return new PersonEvents.NeedsYou(
            asked.at(),
            asked.claimId(),
            asked.claimNumber(),
            asked.requestId(),
            asked.title(),
            asked.amount(),
            asked.kind()
        );
    }

    /** The content to write, if the request is a Write of the draft file in the conversation's directory. */
    private static @Nullable String draftContent(RequestPermissionRequest request, Path workingDirectory) {
        if (
            request.toolCall().rawInput() instanceof Map<?, ?> input &&
            input.size() == 2 &&
            input.get("file_path") instanceof String path &&
            input.get("content") instanceof String content &&
            workingDirectory.resolve(path).normalize().equals(workingDirectory.resolve(WorkingDirectory.DRAFT))
        ) {
            return content;
        }
        return null;
    }

    /** The request's description, as text: shown to people, never read by a check. */
    private static @Nullable String description(RequestPermissionRequest request) {
        if (request.toolCall().content() == null) {
            return null;
        }
        return request
            .toolCall()
            .content()
            .stream()
            .filter(ToolCallContentBlock.class::isInstance)
            .map(c -> ((ToolCallContentBlock) c).content())
            .filter(TextContent.class::isInstance)
            .map(c -> ((TextContent) c).text())
            .findFirst()
            .orElse(null);
    }

    private static @Nullable String optionId(RequestPermissionRequest request, PermissionOptionKind kind) {
        return request
            .options()
            .stream()
            .filter(o -> kind.equals(o.kind()))
            .map(PermissionOption::optionId)
            .findFirst()
            .orElse(null);
    }

    private static RequestPermissionResponse answer(@Nullable String optionId, @Nullable Actor actor) {
        if (optionId == null) {
            return new RequestPermissionResponse(new PermissionCancelled());
        }
        return new RequestPermissionResponse(new PermissionSelected(optionId), actor == null ? null : ClaimsMeta.from(actor));
    }

    public static class StaleAnswerException extends RuntimeException {

        StaleAnswerException() {
            super("That permission request is no longer waiting for an answer");
        }
    }
}
