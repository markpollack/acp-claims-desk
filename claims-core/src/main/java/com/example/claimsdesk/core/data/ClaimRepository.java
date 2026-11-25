package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Claim;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;

/** Data access for {@link Claim}. */
public class ClaimRepository extends JpaRepository<Claim, Long> {

    public ClaimRepository(EntityManager em) {
        super(em, Claim.class);
    }

    /** All of them, each with its adjuster and policy loaded. */
    public List<Claim> findAllWithEagerRelationships() {
        return em
            .createQuery(
                "select claim from Claim claim left join fetch claim.assignedAdjuster left join fetch claim.policy order by claim.id",
                Claim.class
            )
            .getResultList();
    }

    /** One, with its adjuster and policy loaded. */
    public Optional<Claim> findOneWithEagerRelationships(Long id) {
        return single(
            em
                .createQuery(
                    "select claim from Claim claim left join fetch claim.assignedAdjuster left join fetch claim.policy where claim.id = :id",
                    Claim.class
                )
                .setParameter("id", id)
        );
    }
}
