package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.ClaimNote;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;

/** Data access for {@link ClaimNote}. */
public class ClaimNoteRepository extends JpaRepository<ClaimNote, Long> {

    public ClaimNoteRepository(EntityManager em) {
        super(em, ClaimNote.class);
    }

    /** All of them, each with its claim loaded. */
    public List<ClaimNote> findAllWithEagerRelationships() {
        return em
            .createQuery("select claimNote from ClaimNote claimNote left join fetch claimNote.claim order by claimNote.id", ClaimNote.class)
            .getResultList();
    }

    /** One, with its claim loaded. */
    public Optional<ClaimNote> findOneWithEagerRelationships(Long id) {
        return single(
            em
                .createQuery(
                    "select claimNote from ClaimNote claimNote left join fetch claimNote.claim where claimNote.id = :id",
                    ClaimNote.class
                )
                .setParameter("id", id)
        );
    }

    /** The claim's timeline, oldest first. */
    public List<ClaimNote> findByClaimId(Long claimId) {
        return em
            .createQuery(
                "select claimNote from ClaimNote claimNote left join fetch claimNote.claim where claimNote.claim.id = :claimId order by claimNote.createdAt, claimNote.id",
                ClaimNote.class
            )
            .setParameter("claimId", claimId)
            .getResultList();
    }
}
