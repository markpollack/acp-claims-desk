package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.ClaimNote;
import jakarta.persistence.EntityManager;
import java.util.List;

/** Data access for {@link ClaimNote}, on the application's {@link EntityManager}. */
public class ClaimNoteRepository {

    private final EntityManager em;

    public ClaimNoteRepository(EntityManager em) {
        this.em = em;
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

    /** Adds a note to the timeline. */
    public ClaimNote add(ClaimNote note) {
        em.persist(note);
        return note;
    }
}
