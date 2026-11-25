package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.PolicyHolder;
import jakarta.persistence.EntityManager;

/** Data access for {@link PolicyHolder}. */
public class PolicyHolderRepository extends JpaRepository<PolicyHolder, Long> {

    public PolicyHolderRepository(EntityManager em) {
        super(em, PolicyHolder.class);
    }
}
