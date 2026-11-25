package com.example.claimsdesk.core.claims;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.Roles;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.error.ForbiddenException;
import java.util.List;

/**
 * The claims list and the claim page, for adjusters and supervisors, each seeing only the claims they may
 * ({@link ClaimAccess}). Read only: claims arrive as sample data, and a decision is recorded through
 * {@link ClaimDecisionService}, never by editing the claim.
 */
public class ClaimService {

    private final ClaimRepository claimRepository;
    private final ClaimAccess claimAccess;

    public ClaimService(ClaimRepository claimRepository, ClaimAccess claimAccess) {
        this.claimRepository = claimRepository;
        this.claimAccess = claimAccess;
    }

    /** The claims the actor may see, each with its adjuster and policy, by id. */
    public List<Claim> claims(Actor actor) {
        Roles.requireClaimsDesk(actor);
        return claimRepository
            .findAllWithEagerRelationships()
            .stream()
            .filter(claim -> ClaimAccess.canSee(claim, actor))
            .toList();
    }

    /**
     * The claim, if the actor may see it.
     *
     * @throws ClaimAccess.NoSuchClaimException (404) if there is no such claim
     * @throws ForbiddenException (403) if the actor may not see it
     */
    public Claim claim(Long id, Actor actor) {
        Roles.requireClaimsDesk(actor);
        return claimAccess.claim(id, actor);
    }
}
