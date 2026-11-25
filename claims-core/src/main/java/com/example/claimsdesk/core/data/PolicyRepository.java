package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Policy;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;

/** Data access for {@link Policy}. */
public class PolicyRepository extends JpaRepository<Policy, Long> {

    public PolicyRepository(EntityManager em) {
        super(em, Policy.class);
    }

    /** All of them, each with its policyholder loaded. */
    public List<Policy> findAllWithEagerRelationships() {
        return em
            .createQuery("select policy from Policy policy left join fetch policy.policyHolder order by policy.id", Policy.class)
            .getResultList();
    }

    /** One, with its policyholder loaded. */
    public Optional<Policy> findOneWithEagerRelationships(Long id) {
        return single(
            em
                .createQuery("select policy from Policy policy left join fetch policy.policyHolder where policy.id = :id", Policy.class)
                .setParameter("id", id)
        );
    }
}
