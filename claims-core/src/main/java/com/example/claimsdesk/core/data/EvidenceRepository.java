package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Evidence;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;

/** Data access for {@link Evidence}. */
public class EvidenceRepository extends JpaRepository<Evidence, Long> {

    public EvidenceRepository(EntityManager em) {
        super(em, Evidence.class);
    }

    /** All of them, each with its claim loaded. */
    public List<Evidence> findAllWithEagerRelationships() {
        return em
            .createQuery("select evidence from Evidence evidence left join fetch evidence.claim order by evidence.id", Evidence.class)
            .getResultList();
    }

    /** One, with its claim loaded. */
    public Optional<Evidence> findOneWithEagerRelationships(Long id) {
        return single(
            em
                .createQuery(
                    "select evidence from Evidence evidence left join fetch evidence.claim where evidence.id = :id",
                    Evidence.class
                )
                .setParameter("id", id)
        );
    }

    /** The claim's evidence, by file name. */
    public List<Evidence> findByClaimId(Long claimId) {
        return em
            .createQuery(
                "select evidence from Evidence evidence where evidence.claim.id = :claimId order by evidence.fileName",
                Evidence.class
            )
            .setParameter("claimId", claimId)
            .getResultList();
    }
}
