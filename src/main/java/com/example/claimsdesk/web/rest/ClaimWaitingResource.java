package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.repository.ClaimRepository;
import com.example.claimsdesk.security.Actors;
import com.example.claimsdesk.security.ClaimAccess;
import com.example.claimsdesk.service.PermissionDesk;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * What is waiting for a person, for the home page: the claims the caller may see whose conversation has a permission
 * request no one has answered yet. Read only; the answer is still given in the claim's conversation.
 */
@RestController
public class ClaimWaitingResource {

    /** A claim with a request waiting for an answer. */
    public record Waiting(Long claimId, String claimNumber) {}

    private final PermissionDesk permissionDesk;
    private final ClaimRepository claimRepository;
    private final ClaimAccess claimAccess;

    public ClaimWaitingResource(PermissionDesk permissionDesk, ClaimRepository claimRepository, ClaimAccess claimAccess) {
        this.permissionDesk = permissionDesk;
        this.claimRepository = claimRepository;
        this.claimAccess = claimAccess;
    }

    /** {@code GET /api/claims/waiting}: the same claims as {@code GET /api/claims} would show, only those waiting. */
    @GetMapping("/api/claims/waiting")
    public List<Waiting> waiting(Authentication authentication) {
        Actor actor = Actors.of(authentication);
        return permissionDesk
            .claimsWithPendingRequests()
            .stream()
            .map(claimRepository::findOneWithToOneRelationships)
            .flatMap(Optional::stream)
            .filter(claim -> claimAccess.canSee(claim, actor))
            .map(claim -> new Waiting(claim.getId(), claim.getClaimNumber()))
            .sorted(Comparator.comparing(Waiting::claimNumber))
            .toList();
    }
}
