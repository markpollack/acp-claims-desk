package com.example.claimsdesk.core.conversation;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.Roles;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What is waiting for a person, for the home page ({@code GET /api/claims/waiting}): the requests no one has answered
 * yet in the conversations of the claims the caller may see. Read only; the answer is still given in the claim's
 * conversation, where the server checks it again.
 */
public class WaitingList {

    /**
     * A request waiting for an answer, on a claim: a draft {@code write} or an {@code approval} of {@code amount}, the
     * role that may answer it ({@code supervisor} or {@code adjuster}; {@code null}: anyone who may see the claim), and
     * whether the caller may.
     */
    public record Waiting(
        Long claimId,
        String claimNumber,
        String requestId,
        String kind,
        @Nullable String amount,
        @Nullable String requiredRole,
        boolean needsMe
    ) {}

    private final PermissionDesk permissionDesk;

    public WaitingList(PermissionDesk permissionDesk) {
        this.permissionDesk = permissionDesk;
    }

    /** On the same claims as the claim list would show, only those waiting, by claim number. */
    public List<Waiting> waiting(Actor actor) {
        Roles.requireClaimsDesk(actor);
        return permissionDesk.waiting(actor).stream().sorted(Comparator.comparing(Waiting::claimNumber)).toList();
    }
}
