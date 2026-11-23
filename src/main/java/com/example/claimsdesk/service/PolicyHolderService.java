package com.example.claimsdesk.service;

import com.example.claimsdesk.domain.PolicyHolder;
import com.example.claimsdesk.repository.PolicyHolderRepository;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.example.claimsdesk.domain.PolicyHolder}.
 */
@Service
@Transactional
public class PolicyHolderService {

    private static final Logger LOG = LoggerFactory.getLogger(PolicyHolderService.class);

    private final PolicyHolderRepository policyHolderRepository;

    public PolicyHolderService(PolicyHolderRepository policyHolderRepository) {
        this.policyHolderRepository = policyHolderRepository;
    }

    /**
     * Save a policyHolder.
     *
     * @param policyHolder the entity to save.
     * @return the persisted entity.
     */
    public PolicyHolder save(PolicyHolder policyHolder) {
        LOG.debug("Request to save PolicyHolder : {}", policyHolder);
        return policyHolderRepository.save(policyHolder);
    }

    /**
     * Update a policyHolder.
     *
     * @param policyHolder the entity to save.
     * @return the persisted entity.
     */
    public PolicyHolder update(PolicyHolder policyHolder) {
        LOG.debug("Request to update PolicyHolder : {}", policyHolder);
        return policyHolderRepository.save(policyHolder);
    }

    /**
     * Partially update a policyHolder.
     *
     * @param policyHolder the entity to update partially.
     * @return the persisted entity.
     */
    public Optional<PolicyHolder> partialUpdate(PolicyHolder policyHolder) {
        LOG.debug("Request to partially update PolicyHolder : {}", policyHolder);

        return policyHolderRepository
            .findById(policyHolder.getId())
            .map(existingPolicyHolder -> {
                updateIfPresent(existingPolicyHolder::setName, policyHolder.getName());
                updateIfPresent(existingPolicyHolder::setEmail, policyHolder.getEmail());
                updateIfPresent(existingPolicyHolder::setPhone, policyHolder.getPhone());

                return existingPolicyHolder;
            })
            .map(policyHolderRepository::save);
    }

    /**
     * Get all the policyHolders.
     *
     * @return the list of entities.
     */
    @Transactional(readOnly = true)
    public List<PolicyHolder> findAll() {
        LOG.debug("Request to get all PolicyHolders");
        return policyHolderRepository.findAll();
    }

    /**
     * Get one policyHolder by id.
     *
     * @param id the id of the entity.
     * @return the entity.
     */
    @Transactional(readOnly = true)
    public Optional<PolicyHolder> findOne(Long id) {
        LOG.debug("Request to get PolicyHolder : {}", id);
        return policyHolderRepository.findById(id);
    }

    /**
     * Delete the policyHolder by id.
     *
     * @param id the id of the entity.
     */
    public void delete(Long id) {
        LOG.debug("Request to delete PolicyHolder : {}", id);
        policyHolderRepository.deleteById(id);
    }

    private <T> void updateIfPresent(Consumer<T> setter, T value) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
