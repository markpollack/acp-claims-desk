package com.example.claimsdesk.core.entities;

import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.PolicyHolderRepository;
import com.example.claimsdesk.core.domain.PolicyHolder;

/** The policyHolder entity screens: supervisors only. */
public class PolicyHolderService extends EntityService<PolicyHolder> {

    public PolicyHolderService(Transactions tx, PolicyHolderRepository policyHolderRepository) {
        super(tx, policyHolderRepository, "policyHolder", PolicyHolder::getId);
    }

    @Override
    protected void patch(PolicyHolder existing, PolicyHolder patch) {
        updateIfPresent(existing::setName, patch.getName());
        updateIfPresent(existing::setEmail, patch.getEmail());
        updateIfPresent(existing::setPhone, patch.getPhone());
    }
}
