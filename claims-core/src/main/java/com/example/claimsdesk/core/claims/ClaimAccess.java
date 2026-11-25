package com.example.claimsdesk.core.claims;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.error.ForbiddenException;
import com.example.claimsdesk.core.error.NotFoundException;
import org.jspecify.annotations.Nullable;

/**
 * Who may see a claim: its assigned adjuster, or a supervisor. Nobody else, so a signed-in {@code user} sees none.
 * The claim pages, the conversation and the approval all ask here.
 */
public class ClaimAccess {

    private final ClaimRepository claimRepository;

    public ClaimAccess(ClaimRepository claimRepository) {
        this.claimRepository = claimRepository;
    }

    public static boolean canSee(Claim claim, Actor actor) {
        return canSee(claim.getAssignedAdjuster() == null ? null : claim.getAssignedAdjuster().getLogin(), actor);
    }

    /** Whether the actor may see a claim assigned to this adjuster: a supervisor sees all, an adjuster their own. */
    public static boolean canSee(@Nullable String assignedAdjuster, Actor actor) {
        if (actor.isSupervisor()) {
            return true;
        }
        return actor.isAdjuster() && actor.login().equals(assignedAdjuster);
    }

    /**
     * The claim, with its policy and adjuster, if the actor may see it.
     *
     * @throws NoSuchClaimException (404) if there is no such claim
     * @throws ForbiddenException (403) if the actor may not see it
     */
    public Claim claim(Long claimId, Actor actor) {
        Claim claim = claimRepository.findOneWithEagerRelationships(claimId).orElseThrow(NoSuchClaimException::new);
        if (!canSee(claim, actor)) {
            throw new ForbiddenException("Not your claim");
        }
        return claim;
    }

    public static class NoSuchClaimException extends NotFoundException {

        NoSuchClaimException() {
            super("No such claim");
        }
    }
}
