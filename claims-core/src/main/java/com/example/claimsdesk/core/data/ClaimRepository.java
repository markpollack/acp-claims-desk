package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Claim;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;

/** Data access for {@link Claim}, on the application's {@link EntityManager}. */
public class ClaimRepository {

    private final EntityManager em;

    public ClaimRepository(EntityManager em) {
        this.em = em;
    }

    /** All of them, each with its adjuster and policy loaded, by id. */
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
        return em
            .createQuery(
                "select claim from Claim claim left join fetch claim.assignedAdjuster left join fetch claim.policy where claim.id = :id",
                Claim.class
            )
            .setParameter("id", id)
            .getResultList()
            .stream()
            .findFirst();
    }

    public Claim getReference(Long id) {
        return em.getReference(Claim.class, id);
    }
}
