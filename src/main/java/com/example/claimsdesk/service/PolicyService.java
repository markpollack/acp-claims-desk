package com.example.claimsdesk.service;

import com.example.claimsdesk.domain.Policy;
import com.example.claimsdesk.repository.PolicyRepository;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.example.claimsdesk.domain.Policy}.
 */
@Service
@Transactional
public class PolicyService {

    private static final Logger LOG = LoggerFactory.getLogger(PolicyService.class);

    private final PolicyRepository policyRepository;

    public PolicyService(PolicyRepository policyRepository) {
        this.policyRepository = policyRepository;
    }

    /**
     * Save a policy.
     *
     * @param policy the entity to save.
     * @return the persisted entity.
     */
    public Policy save(Policy policy) {
        LOG.debug("Request to save Policy : {}", policy);
        return policyRepository.save(policy);
    }

    /**
     * Update a policy.
     *
     * @param policy the entity to save.
     * @return the persisted entity.
     */
    public Policy update(Policy policy) {
        LOG.debug("Request to update Policy : {}", policy);
        return policyRepository.save(policy);
    }

    /**
     * Partially update a policy.
     *
     * @param policy the entity to update partially.
     * @return the persisted entity.
     */
    public Optional<Policy> partialUpdate(Policy policy) {
        LOG.debug("Request to partially update Policy : {}", policy);

        return policyRepository
            .findById(policy.getId())
            .map(existingPolicy -> {
                updateIfPresent(existingPolicy::setPolicyNumber, policy.getPolicyNumber());
                updateIfPresent(existingPolicy::setStatus, policy.getStatus());
                updateIfPresent(existingPolicy::setStartDate, policy.getStartDate());
                updateIfPresent(existingPolicy::setEndDate, policy.getEndDate());
                updateIfPresent(existingPolicy::setDeductible, policy.getDeductible());
                updateIfPresent(existingPolicy::setWordingFile, policy.getWordingFile());

                return existingPolicy;
            })
            .map(policyRepository::save);
    }

    /**
     * Get all the policies.
     *
     * @return the list of entities.
     */
    @Transactional(readOnly = true)
    public List<Policy> findAll() {
        LOG.debug("Request to get all Policies");
        return policyRepository.findAll();
    }

    /**
     * Get all the policies with eager load of many-to-many relationships.
     *
     * @return the list of entities.
     */
    public List<Policy> findAllWithEagerRelationships() {
        return policyRepository.findAllWithEagerRelationships();
    }

    /**
     * Get one policy by id.
     *
     * @param id the id of the entity.
     * @return the entity.
     */
    @Transactional(readOnly = true)
    public Optional<Policy> findOne(Long id) {
        LOG.debug("Request to get Policy : {}", id);
        return policyRepository.findOneWithEagerRelationships(id);
    }

    /**
     * Delete the policy by id.
     *
     * @param id the id of the entity.
     */
    public void delete(Long id) {
        LOG.debug("Request to delete Policy : {}", id);
        policyRepository.deleteById(id);
    }

    private <T> void updateIfPresent(Consumer<T> setter, T value) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
