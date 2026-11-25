package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Evidence;
import jakarta.persistence.EntityManager;
import java.util.List;

/** Data access for {@link Evidence}, on the application's {@link EntityManager}. */
public class EvidenceRepository {

    private final EntityManager em;

    public EvidenceRepository(EntityManager em) {
        this.em = em;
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
