package com.example.claimsdesk.core.claims;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.data.ClaimNoteRepository;
import com.example.claimsdesk.core.data.CoverageRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.ClaimNote;
import com.example.claimsdesk.core.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.core.domain.enumeration.NoteKind;
import com.example.claimsdesk.core.error.ForbiddenException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Recording a decision on a claim, and reading its timeline. Only a person approves, here, and the server checks
 * their authority: an adjuster up to the desk's limit, a supervisor above it. The amount is checked against the payable
 * maximum, computed here from the policy, never taken from anything the agent wrote. The agent writes drafts; it has
 * no way to call this. This is the only way a claim becomes approved: nothing else writes the decision fields.
 */
public class ClaimDecisionService {

    private final ClaimAccess claimAccess;
    private final ClaimNoteRepository claimNoteRepository;
    private final CoverageRepository coverageRepository;
    private final BigDecimal adjusterLimit;

    public ClaimDecisionService(
        ClaimAccess claimAccess,
        ClaimNoteRepository claimNoteRepository,
        CoverageRepository coverageRepository,
        ClaimsAgentProperties properties
    ) {
        this.claimAccess = claimAccess;
        this.claimNoteRepository = claimNoteRepository;
        this.coverageRepository = coverageRepository;
        this.adjusterLimit = properties.adjusterLimit();
    }

    /** A recorded approval: the claim, now approved, and its decision note on the timeline. */
    public record Decision(Claim claim, ClaimNote note) {}

    /**
     * Approves the claim for the amount payable, after the deductible, if the actor has the authority. A write: the
     * application calls it inside its own transaction.
     *
     * @throws ForbiddenException if the amount is above an adjuster's limit and the actor is not a supervisor
     * @throws IllegalArgumentException if the claim is not in review, or the amount is more than the policy pays
     */
    public Decision approve(Long claimId, BigDecimal amount, Actor actor) {
        Claim claim = claimAccess.claim(claimId, actor);
        if (!actor.isSupervisor() && amount.compareTo(adjusterLimit) > 0) {
            throw new ForbiddenException("Above the adjuster's limit of $" + adjusterLimit + "; the supervisor approves");
        }
        if (claim.getStatus() != ClaimStatus.IN_REVIEW || amount.signum() <= 0) {
            throw new IllegalArgumentException("This claim cannot be approved for " + amount);
        }
        BigDecimal maximum = payableMaximum(claim);
        if (amount.compareTo(maximum) > 0) {
            throw new IllegalArgumentException(
                "$" +
                    amount +
                    " is more than the policy pays on this claim, $" +
                    maximum +
                    ": the amount claimed less the deductible, within the limit for its peril"
            );
        }
        claim.status(ClaimStatus.APPROVED).amountApproved(amount);
        ClaimNote note = claimNoteRepository.add(
            new ClaimNote()
                .claim(claim)
                .kind(NoteKind.DECISION)
                .author(actor.login())
                .body("Approved: $" + amount + " payable.")
                .createdAt(Instant.now())
        );
        return new Decision(claim, note);
    }

    /**
     * The most the policy pays on this claim: the amount claimed less the policy's deductible (clause 4.1), capped at
     * the limit for the claim's peril (clauses 5.1 and 5.2); zero when the policy does not cover the peril. Computed
     * from the policy's records, so no figure the agent proposes can raise it.
     */
    public BigDecimal payableMaximum(Claim claim) {
        BigDecimal afterDeductible = claim.getAmountClaimed().subtract(claim.getPolicy().getDeductible()).max(BigDecimal.ZERO);
        return coverageRepository
            .findFirstByPolicyIdAndPeril(claim.getPolicy().getId(), claim.getPeril())
            .map(coverage -> afterDeductible.min(coverage.getCoverageLimit()))
            .orElse(BigDecimal.ZERO);
    }

    /** The claim's notes, oldest first. */
    public List<ClaimNote> timeline(Long claimId, Actor actor) {
        claimAccess.claim(claimId, actor);
        return claimNoteRepository.findByClaimId(claimId);
    }
}
