package com.example.claimsdesk.core.entities;

import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.PolicyRepository;
import com.example.claimsdesk.core.domain.Policy;
import java.util.List;
import java.util.Optional;

/** The policy entity screens: supervisors only. */
public class PolicyService extends EntityService<Policy> {

    private final PolicyRepository policyRepository;

    public PolicyService(Transactions tx, PolicyRepository policyRepository) {
        super(tx, policyRepository, "policy", Policy::getId);
        this.policyRepository = policyRepository;
    }

    @Override
    protected List<Policy> findAllEager() {
        return policyRepository.findAllWithEagerRelationships();
    }

    @Override
    protected Optional<Policy> findOneEager(Long id) {
        return policyRepository.findOneWithEagerRelationships(id);
    }

    @Override
    protected void patch(Policy existing, Policy patch) {
        updateIfPresent(existing::setPolicyNumber, patch.getPolicyNumber());
        updateIfPresent(existing::setStatus, patch.getStatus());
        updateIfPresent(existing::setStartDate, patch.getStartDate());
        updateIfPresent(existing::setEndDate, patch.getEndDate());
        updateIfPresent(existing::setDeductible, patch.getDeductible());
        updateIfPresent(existing::setWordingFile, patch.getWordingFile());
    }
}
