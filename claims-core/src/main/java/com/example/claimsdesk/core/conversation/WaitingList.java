package com.example.claimsdesk.core.conversation;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.Roles;
import com.example.claimsdesk.core.claims.ClaimAccess;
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
    private final ClaimAccess claimAccess;

    public WaitingList(PermissionDesk permissionDesk, ClaimAccess claimAccess) {
        this.permissionDesk = permissionDesk;
        this.claimAccess = claimAccess;
    }

    /** On the same claims as the claim list would show, only those waiting, by claim number. */
    public List<Waiting> waiting(Actor actor) {
        Roles.requireClaimsDesk(actor);
        return permissionDesk
            .pending()
            .stream()
            .filter(asked -> claimAccess.canSee(asked.claimId(), actor))
            .map(asked ->
                new Waiting(
                    asked.claimId(),
                    asked.claimNumber(),
                    asked.requestId(),
                    asked.kind(),
                    asked.amount(),
                    asked.requiredRole(),
                    asked.roleAllows(actor)
                )
            )
            .sorted(Comparator.comparing(Waiting::claimNumber))
            .toList();
    }
}
