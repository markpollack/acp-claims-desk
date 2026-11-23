package com.example.claimsdesk.security;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.repository.ClaimRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Who may see a claim: its assigned adjuster, or a supervisor. Nobody else, so JHipster's {@code admin} and
 * {@code user} see none. The claim pages, the chat and the approval all ask here.
 */
@Component
public class ClaimAccess {

    private final ClaimRepository claimRepository;

    public ClaimAccess(ClaimRepository claimRepository) {
        this.claimRepository = claimRepository;
    }

    public boolean canSee(Claim claim, Actor actor) {
        if (actor.isSupervisor()) {
            return true;
        }
        return actor.isAdjuster() && claim.getAssignedAdjuster() != null && actor.login().equals(claim.getAssignedAdjuster().getLogin());
    }

    /** The claim, with its policy and adjuster, if the actor may see it. */
    public Claim claim(Long claimId, Actor actor) {
        Claim claim = claimRepository.findOneWithToOneRelationships(claimId).orElseThrow(NoSuchClaimException::new);
        if (!canSee(claim, actor)) {
            throw new AccessDeniedException("Not your claim");
        }
        return claim;
    }

    @ResponseStatus(HttpStatus.NOT_FOUND)
    public static class NoSuchClaimException extends RuntimeException {

        NoSuchClaimException() {
            super("No such claim");
        }
    }
}
