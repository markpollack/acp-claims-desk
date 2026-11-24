package com.example.claimsdesk.service;

import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionCancelled;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.agent.ClaimsMeta;
import com.example.claimsdesk.agent.WorkingDirectory;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Claude Code's permission requests, each its own decision by one person in the conversation.
 *
 * <p>The server decides first: the only request anyone may allow is the Write of the conversation's decision draft
 * ({@link WorkingDirectory#DRAFT}). Anything else, the policy wording and the evidence included, is refused before
 * anyone is asked, whatever they would have clicked. The draft write becomes a pending request, shown in the
 * conversation with "Yes, once" and "No"; never an "always" option. The first answer from someone who may see the
 * claim decides it; a second answer, or an answer for another conversation, is refused.
 */
@Component
public class PermissionDesk {

    private static final Logger LOG = LoggerFactory.getLogger(PermissionDesk.class);

    /** A request waiting for a person: what it would write, and the two options offered. */
    record Pending(
        String id,
        Long claimId,
        String sessionId,
        String content,
        String allowOnce,
        String rejectOnce,
        CompletableFuture<RequestPermissionResponse> answer
    ) {}

    /** A draft write a person allowed: what was allowed, and by whom. */
    public record AllowedDraft(String content, String allowedBy) {}

    /** The open conversations' working directories, by ACP session. */
    private record Conversation(Long claimId, Path workingDirectory) {}

    private final ChatEvents events;
    private final ClaimsAgentProperties properties;
    private final Map<String, Conversation> conversations = new ConcurrentHashMap<>();
    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final Map<String, AllowedDraft> allowed = new ConcurrentHashMap<>();

    public PermissionDesk(ChatEvents events, ClaimsAgentProperties properties) {
        this.events = events;
        this.properties = properties;
    }

    void opened(String sessionId, Long claimId, Path workingDirectory) {
        conversations.put(sessionId, new Conversation(claimId, workingDirectory));
    }

    void closed(String sessionId) {
        conversations.remove(sessionId);
        allowed.remove(sessionId);
    }

    /** Called by the in-process ACP client when the agent asks permission; waits until a person answers. */
    public RequestPermissionResponse ask(RequestPermissionRequest request) {
        String sessionId = request.sessionId();
        String title = String.valueOf(request.toolCall().title());
        Conversation conversation = conversations.get(sessionId);
        String content = conversation == null ? null : draftContent(request, conversation.workingDirectory());
        String allowOnce = optionId(request, PermissionOptionKind.ALLOW_ONCE);
        String rejectOnce = optionId(request, PermissionOptionKind.REJECT_ONCE);
        if (content == null || allowOnce == null || rejectOnce == null) {
            LOG.info("Permission refused by the server in {}: {}", sessionId, title);
            events.permission(sessionId, new ChatEvents.Permission(null, title, null, "refused", "server"));
            return answer(rejectOnce, null);
        }
        Pending asked = new Pending(
            UUID.randomUUID().toString(),
            conversation.claimId(),
            sessionId,
            content,
            allowOnce,
            rejectOnce,
            new CompletableFuture<>()
        );
        pending.put(asked.id(), asked);
        events.permission(sessionId, new ChatEvents.Permission(asked.id(), title, content, "pending", null));
        try {
            return asked.answer().get(properties.permissionTimeout().toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException | ExecutionException e) {
            events.permission(sessionId, new ChatEvents.Permission(asked.id(), title, null, "expired", null));
            return new RequestPermissionResponse(new PermissionCancelled());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new RequestPermissionResponse(new PermissionCancelled());
        } finally {
            pending.remove(asked.id());
        }
    }

    /**
     * One person's answer to one pending request of the claim's conversation. The caller has already checked that the
     * person may see the claim. The answer goes back to the agent with its sender in {@code _meta}.
     */
    void answer(Long claimId, String requestId, boolean allow, Actor actor) {
        Pending request = pending.get(requestId);
        if (request == null || !request.claimId().equals(claimId) || !pending.remove(requestId, request)) {
            throw new StaleAnswerException();
        }
        if (allow) {
            allowed.put(request.sessionId(), new AllowedDraft(request.content(), actor.login()));
        }
        events.permission(
            request.sessionId(),
            new ChatEvents.Permission(requestId, null, null, allow ? "allowed" : "rejected", actor.login())
        );
        request.answer().complete(answer(allow ? request.allowOnce() : request.rejectOnce(), actor));
    }

    /**
     * The claims whose conversation has a request waiting for a person's answer. Read only: it decides nothing and
     * answers nothing; the caller still checks who may see each claim.
     */
    public Set<Long> claimsWithPendingRequests() {
        return pending.values().stream().map(Pending::claimId).collect(Collectors.toUnmodifiableSet());
    }

    /** The draft write allowed in this conversation since the last call, if any. */
    Optional<AllowedDraft> takeAllowedDraft(String sessionId) {
        return Optional.ofNullable(allowed.remove(sessionId));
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
