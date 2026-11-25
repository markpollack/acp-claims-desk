package com.example.claimsdesk.core.claims;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.error.ForbiddenException;
import com.example.claimsdesk.core.error.NotFoundException;

/**
 * Who may see a claim: its assigned adjuster, or a supervisor. Nobody else, so JHipster's {@code admin} and
 * {@code user} see none. The claim pages, the chat and the approval all ask here.
 */
public class ClaimAccess {

    private final Transactions tx;
    private final ClaimRepository claimRepository;

    public ClaimAccess(Transactions tx, ClaimRepository claimRepository) {
        this.tx = tx;
        this.claimRepository = claimRepository;
    }

    public boolean canSee(Claim claim, Actor actor) {
        if (actor.isSupervisor()) {
            return true;
        }
        return actor.isAdjuster() && claim.getAssignedAdjuster() != null && actor.login().equals(claim.getAssignedAdjuster().getLogin());
    }

    /** Whether the claim exists and the actor may see it. */
    public boolean canSee(Long claimId, Actor actor) {
        return tx.read(() ->
            claimRepository
                .findOneWithEagerRelationships(claimId)
                .filter(claim -> canSee(claim, actor))
                .isPresent()
        );
    }

    /**
     * The claim, with its policy and adjuster, if the actor may see it.
     *
     * @throws NoSuchClaimException (404) if there is no such claim
     * @throws ForbiddenException (403) if the actor may not see it
     */
    public Claim claim(Long claimId, Actor actor) {
        Claim claim = tx.read(() -> claimRepository.findOneWithEagerRelationships(claimId)).orElseThrow(NoSuchClaimException::new);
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
