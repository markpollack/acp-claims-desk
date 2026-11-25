package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.repository.ClaimRepository;
import com.example.claimsdesk.security.Actors;
import com.example.claimsdesk.security.ClaimAccess;
import com.example.claimsdesk.service.PermissionDesk;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * What is waiting for a person, for the home page: the requests no one has answered yet in the conversations of the
 * claims the caller may see. Read only; the answer is still given in the claim's conversation, where the server checks
 * it again.
 */
@RestController
public class ClaimWaitingResource {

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
    private final ClaimRepository claimRepository;
    private final ClaimAccess claimAccess;

    public ClaimWaitingResource(PermissionDesk permissionDesk, ClaimRepository claimRepository, ClaimAccess claimAccess) {
        this.permissionDesk = permissionDesk;
        this.claimRepository = claimRepository;
        this.claimAccess = claimAccess;
    }

    /** {@code GET /api/claims/waiting}: on the same claims as {@code GET /api/claims} would show, only those waiting. */
    @GetMapping("/api/claims/waiting")
    public List<Waiting> waiting(Authentication authentication) {
        Actor actor = Actors.of(authentication);
        return permissionDesk
            .pending()
            .stream()
            .filter(asked -> visible(asked.claimId(), actor))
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

    private boolean visible(Long claimId, Actor actor) {
        return claimRepository.findOneWithToOneRelationships(claimId).filter(claim -> claimAccess.canSee(claim, actor)).isPresent();
    }
}
