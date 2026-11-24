package com.example.claimsdesk.service;

import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.repository.ClaimRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.example.claimsdesk.domain.Claim}.
 *
 * <p>These generic writes may not record a decision: they refuse to set or change the approved amount, and to move a
 * claim into or out of {@code APPROVED} or {@code PAID}. A decision goes through {@link ClaimDecisionService}, which
 * checks the person's authority and the payable maximum.
 */
@Service
@Transactional
public class ClaimService {

    private static final Logger LOG = LoggerFactory.getLogger(ClaimService.class);

    private final ClaimRepository claimRepository;

    public ClaimService(ClaimRepository claimRepository) {
        this.claimRepository = claimRepository;
    }

    /**
     * Save a claim.
     *
     * @param claim the entity to save.
     * @return the persisted entity.
     */
    public Claim save(Claim claim) {
        LOG.debug("Request to save Claim : {}", claim);
        noDecision(claim.getStatus(), claim.getAmountApproved(), null, null);
        return claimRepository.save(claim);
    }

    /**
     * Update a claim.
     *
     * @param claim the entity to save.
     * @return the persisted entity.
     */
    public Claim update(Claim claim) {
        LOG.debug("Request to update Claim : {}", claim);
        Claim existing = claimRepository.findById(claim.getId()).orElseThrow();
        noDecision(claim.getStatus(), claim.getAmountApproved(), existing.getStatus(), existing.getAmountApproved());
        return claimRepository.save(claim);
    }

    /**
     * Partially update a claim.
     *
     * @param claim the entity to update partially.
     * @return the persisted entity.
     */
    public Optional<Claim> partialUpdate(Claim claim) {
        LOG.debug("Request to partially update Claim : {}", claim);

        return claimRepository
            .findById(claim.getId())
            .map(existingClaim -> {
                noDecision(
                    claim.getStatus() == null ? existingClaim.getStatus() : claim.getStatus(),
                    claim.getAmountApproved() == null ? existingClaim.getAmountApproved() : claim.getAmountApproved(),
                    existingClaim.getStatus(),
                    existingClaim.getAmountApproved()
                );
                updateIfPresent(existingClaim::setClaimNumber, claim.getClaimNumber());
                updateIfPresent(existingClaim::setStatus, claim.getStatus());
                updateIfPresent(existingClaim::setPeril, claim.getPeril());
                updateIfPresent(existingClaim::setLossDate, claim.getLossDate());
                updateIfPresent(existingClaim::setReportedDate, claim.getReportedDate());
                updateIfPresent(existingClaim::setDescription, claim.getDescription());
                updateIfPresent(existingClaim::setAmountClaimed, claim.getAmountClaimed());
                updateIfPresent(existingClaim::setAmountApproved, claim.getAmountApproved());

                return existingClaim;
            })
            .map(claimRepository::save);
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
            throw new AccessDeniedException("A decision is recorded through the claim's approval, not by editing the claim");
        }
    }

    /**
     * Get all the claims.
     *
     * @return the list of entities.
     */
    @Transactional(readOnly = true)
    public List<Claim> findAll() {
        LOG.debug("Request to get all Claims");
        return claimRepository.findAll();
    }

    /**
     * Get all the claims with eager load of many-to-many relationships.
     *
     * @return the list of entities.
     */
    public List<Claim> findAllWithEagerRelationships() {
        return claimRepository.findAllWithEagerRelationships();
    }

    /**
     * Get one claim by id.
     *
     * @param id the id of the entity.
     * @return the entity.
     */
    @Transactional(readOnly = true)
    public Optional<Claim> findOne(Long id) {
        LOG.debug("Request to get Claim : {}", id);
        return claimRepository.findOneWithEagerRelationships(id);
    }

    /**
     * Delete the claim by id.
     *
     * @param id the id of the entity.
     */
    public void delete(Long id) {
        LOG.debug("Request to delete Claim : {}", id);
        claimRepository.deleteById(id);
    }

    private <T> void updateIfPresent(Consumer<T> setter, T value) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
