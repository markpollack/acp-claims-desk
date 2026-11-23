package com.example.claimsdesk.service;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.ClaimNote;
import com.example.claimsdesk.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.domain.enumeration.NoteKind;
import com.example.claimsdesk.repository.ClaimNoteRepository;
import com.example.claimsdesk.repository.ClaimRepository;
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
 * their authority: an adjuster up to the desk's limit, a supervisor above it. The agent writes drafts; it has no way
 * to call this.
 */
@Service
@Transactional
public class ClaimDecisionService {

    private final ClaimAccess claimAccess;
    private final ClaimRepository claimRepository;
    private final ClaimNoteRepository claimNoteRepository;
    private final BigDecimal adjusterLimit;

    public ClaimDecisionService(
        ClaimAccess claimAccess,
        ClaimRepository claimRepository,
        ClaimNoteRepository claimNoteRepository,
        ClaimsAgentProperties properties
    ) {
        this.claimAccess = claimAccess;
        this.claimRepository = claimRepository;
        this.claimNoteRepository = claimNoteRepository;
        this.adjusterLimit = properties.adjusterLimit();
    }

    /** Approves the claim for the amount payable, after the deductible, if the actor has the authority. */
    public Claim approve(Long claimId, BigDecimal amount, Actor actor) {
        Claim claim = claimAccess.claim(claimId, actor);
        if (!actor.isSupervisor() && amount.compareTo(adjusterLimit) > 0) {
            throw new AccessDeniedException("Above the adjuster's limit of $" + adjusterLimit + "; the supervisor approves");
        }
        if (claim.getStatus() != ClaimStatus.IN_REVIEW || amount.signum() <= 0 || amount.compareTo(claim.getAmountClaimed()) > 0) {
            throw new IllegalArgumentException("This claim cannot be approved for " + amount);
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
