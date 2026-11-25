package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Coverage;
import com.example.claimsdesk.core.domain.enumeration.Peril;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;

/** Data access for {@link Coverage}. */
public class CoverageRepository extends JpaRepository<Coverage, Long> {

    public CoverageRepository(EntityManager em) {
        super(em, Coverage.class);
    }

    /** All of them, each with its policy loaded. */
    public List<Coverage> findAllWithEagerRelationships() {
        return em
            .createQuery("select coverage from Coverage coverage left join fetch coverage.policy order by coverage.id", Coverage.class)
            .getResultList();
    }

    /** One, with its policy loaded. */
    public Optional<Coverage> findOneWithEagerRelationships(Long id) {
        return single(
            em
                .createQuery(
                    "select coverage from Coverage coverage left join fetch coverage.policy where coverage.id = :id",
                    Coverage.class
                )
                .setParameter("id", id)
        );
    }

    /** What the policy pays for the peril, if it covers it. */
    public Optional<Coverage> findFirstByPolicyIdAndPeril(Long policyId, Peril peril) {
        return single(
            em
                .createQuery(
                    "select coverage from Coverage coverage where coverage.policy.id = :policyId and coverage.peril = :peril order by coverage.id",
                    Coverage.class
                )
                .setParameter("policyId", policyId)
                .setParameter("peril", peril)
        );
    }
}
