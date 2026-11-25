package com.example.claimsdesk.core.claims;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.Roles;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.core.entities.EntityService;
import com.example.claimsdesk.core.error.ForbiddenException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * The claim list and page, and the claim entity screens. Adjusters and supervisors read, each only the claims they may
 * see ({@link ClaimAccess}); only supervisors write.
 *
 * <p>These generic writes may not record a decision: they refuse to set or change the approved amount, and to move a
 * claim into or out of {@code APPROVED} or {@code PAID}. A decision goes through {@link ClaimDecisionService}, which
 * checks the person's authority and the payable maximum.
 */
public class ClaimService extends EntityService<Claim> {

    private final ClaimRepository claimRepository;
    private final ClaimAccess claimAccess;

    public ClaimService(Transactions tx, ClaimRepository claimRepository, ClaimAccess claimAccess) {
        super(tx, claimRepository, "claim", Claim::getId);
        this.claimRepository = claimRepository;
        this.claimAccess = claimAccess;
    }

    @Override
    protected void mayRead(Actor actor) {
        Roles.requireClaimsDesk(actor);
    }

    /** The claims the actor may see, each with its adjuster and policy, whatever {@code eagerload} says. */
    @Override
    public List<Claim> findAll(boolean eagerload, Actor actor) {
        mayRead(actor);
        return tx.read(() ->
            claimRepository
                .findAllWithEagerRelationships()
                .stream()
                .filter(claim -> claimAccess.canSee(claim, actor))
                .toList()
        );
    }

    /**
     * The claim, if the actor may see it.
     *
     * @throws ClaimAccess.NoSuchClaimException (404) if there is no such claim
     * @throws ForbiddenException (403) if the actor may not see it
     */
    public Claim claim(Long id, Actor actor) {
        mayRead(actor);
        return claimAccess.claim(id, actor);
    }

    @Override
    public Optional<Claim> findOne(Long id, Actor actor) {
        return Optional.of(claim(id, actor));
    }

    @Override
    protected void beforeWrite(Claim claim, Claim existing) {
        if (existing == null) {
            noDecision(claim.getStatus(), claim.getAmountApproved(), null, null);
        } else {
            noDecision(claim.getStatus(), claim.getAmountApproved(), existing.getStatus(), existing.getAmountApproved());
        }
    }

    @Override
    protected void beforePatch(Claim existing, Claim patch) {
        noDecision(
            patch.getStatus() == null ? existing.getStatus() : patch.getStatus(),
            patch.getAmountApproved() == null ? existing.getAmountApproved() : patch.getAmountApproved(),
            existing.getStatus(),
            existing.getAmountApproved()
        );
    }

    @Override
    protected void patch(Claim existing, Claim patch) {
        updateIfPresent(existing::setClaimNumber, patch.getClaimNumber());
        updateIfPresent(existing::setStatus, patch.getStatus());
        updateIfPresent(existing::setPeril, patch.getPeril());
        updateIfPresent(existing::setLossDate, patch.getLossDate());
        updateIfPresent(existing::setReportedDate, patch.getReportedDate());
        updateIfPresent(existing::setDescription, patch.getDescription());
        updateIfPresent(existing::setAmountClaimed, patch.getAmountClaimed());
        updateIfPresent(existing::setAmountApproved, patch.getAmountApproved());
    }

    /** Refuses a generic write that would record or change a decision; see the class comment. */
    private static void noDecision(ClaimStatus status, BigDecimal amountApproved, ClaimStatus wasStatus, BigDecimal wasAmountApproved) {
        boolean amountChanges =
            wasAmountApproved == null
                ? amountApproved != null && amountApproved.signum() != 0
                : amountApproved == null || amountApproved.compareTo(wasAmountApproved) != 0;
        boolean decided = status == ClaimStatus.APPROVED || status == ClaimStatus.PAID;
        boolean wasDecided = wasStatus == ClaimStatus.APPROVED || wasStatus == ClaimStatus.PAID;
        if (amountChanges || ((decided || wasDecided) && status != wasStatus)) {
            throw new ForbiddenException("A decision is recorded through the claim's approval, not by editing the claim");
        }
    }
}
