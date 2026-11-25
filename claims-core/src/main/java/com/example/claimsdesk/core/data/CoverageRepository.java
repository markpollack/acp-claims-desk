package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Coverage;
import com.example.claimsdesk.core.domain.enumeration.Peril;
import jakarta.persistence.EntityManager;
import java.util.Optional;

/** Data access for {@link Coverage}, on the application's {@link EntityManager}. */
public class CoverageRepository {

    private final EntityManager em;

    public CoverageRepository(EntityManager em) {
        this.em = em;
    }

    /** What the policy pays for the peril, if it covers it. */
    public Optional<Coverage> findFirstByPolicyIdAndPeril(Long policyId, Peril peril) {
        return em
            .createQuery(
                "select coverage from Coverage coverage where coverage.policy.id = :policyId and coverage.peril = :peril order by coverage.id",
                Coverage.class
            )
            .setParameter("policyId", policyId)
            .setParameter("peril", peril)
            .setMaxResults(1)
            .getResultList()
            .stream()
            .findFirst();
    }
}
