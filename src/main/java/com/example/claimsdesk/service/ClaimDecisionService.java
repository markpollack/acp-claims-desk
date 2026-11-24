package com.example.claimsdesk.service;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.ClaimNote;
import com.example.claimsdesk.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.domain.enumeration.NoteKind;
import com.example.claimsdesk.repository.ClaimNoteRepository;
import com.example.claimsdesk.repository.ClaimRepository;
import com.example.claimsdesk.repository.CoverageRepository;
import com.example.claimsdesk.security.ClaimAccess;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recording a decision on a claim, and reading its timeline. Only a person approves, here, and the server checks
 * their authority: an adjuster up to the desk's limit, a supervisor above it. The amount is checked against the payable
 * maximum, computed here from the policy, never taken from anything the agent wrote. The agent writes drafts; it has
 * no way to call this. This is the only way a claim becomes approved: the generated claim endpoints refuse to set the
 * decision fields ({@link ClaimService}).
 */
@Service
@Transactional
public class ClaimDecisionService {

    private final ClaimAccess claimAccess;
    private final ClaimRepository claimRepository;
    private final ClaimNoteRepository claimNoteRepository;
    private final CoverageRepository coverageRepository;
    private final BigDecimal adjusterLimit;

    public ClaimDecisionService(
        ClaimAccess claimAccess,
        ClaimRepository claimRepository,
        ClaimNoteRepository claimNoteRepository,
        CoverageRepository coverageRepository,
        ClaimsAgentProperties properties
    ) {
        this.claimAccess = claimAccess;
        this.claimRepository = claimRepository;
        this.claimNoteRepository = claimNoteRepository;
        this.coverageRepository = coverageRepository;
        this.adjusterLimit = properties.adjusterLimit();
    }

    /** Approves the claim for the amount payable, after the deductible, if the actor has the authority. */
    public Claim approve(Long claimId, BigDecimal amount, Actor actor) {
        Claim claim = claimAccess.claim(claimId, actor);
        if (!actor.isSupervisor() && amount.compareTo(adjusterLimit) > 0) {
            throw new AccessDeniedException("Above the adjuster's limit of $" + adjusterLimit + "; the supervisor approves");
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
        claimNoteRepository.save(
            new ClaimNote()
                .claim(claim)
                .kind(NoteKind.DECISION)
                .author(actor.login())
                .body("Approved: $" + amount + " payable.")
                .createdAt(Instant.now())
        );
        return claimRepository.save(claim);
    }

    /**
     * The most the policy pays on this claim: the amount claimed less the policy's deductible (clause 4.1), capped at
     * the limit for the claim's peril (clauses 5.1 and 5.2); zero when the policy does not cover the peril. Computed
     * from the policy's records, so no figure the agent proposes can raise it.
     */
    @Transactional(readOnly = true)
    public BigDecimal payableMaximum(Claim claim) {
        BigDecimal afterDeductible = claim.getAmountClaimed().subtract(claim.getPolicy().getDeductible()).max(BigDecimal.ZERO);
        return coverageRepository
            .findFirstByPolicyIdAndPeril(claim.getPolicy().getId(), claim.getPeril())
            .map(coverage -> afterDeductible.min(coverage.getCoverageLimit()))
            .orElse(BigDecimal.ZERO);
    }

    /** The claim's notes, oldest first. */
    @Transactional(readOnly = true)
    public List<ClaimNote> timeline(Long claimId, Actor actor) {
        claimAccess.claim(claimId, actor);
        return claimNoteRepository
            .findAllWithToOneRelationships()
            .stream()
            .filter(note -> note.getClaim() != null && claimId.equals(note.getClaim().getId()))
            .sorted(Comparator.comparing(ClaimNote::getCreatedAt))
            .toList();
    }
}
