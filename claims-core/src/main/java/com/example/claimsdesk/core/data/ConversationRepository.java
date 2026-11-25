package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Conversation;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;

/** Data access for {@link Conversation}, on the application's {@link EntityManager}. */
public class ConversationRepository {

    private final EntityManager em;

    public ConversationRepository(EntityManager em) {
        this.em = em;
    }

    /** One, with its participants loaded. No row limit on a query that fetches a collection (Hibernate 6.6 would apply it to the rows). */
    public Optional<Conversation> findOneWithParticipants(Long id) {
        return em
            .createQuery(
                "select conversation from Conversation conversation left join fetch conversation.participants where conversation.id = :id",
                Conversation.class
            )
            .setParameter("id", id)
            .getResultList()
            .stream()
            .findFirst();
    }

    /** The claim's conversations, each with its participants loaded. */
    public List<Conversation> findByClaimIdWithParticipants(Long claimId) {
        return em
            .createQuery(
                "select distinct conversation from Conversation conversation left join fetch conversation.participants where conversation.claim.id = :claimId order by conversation.id",
                Conversation.class
            )
            .setParameter("claimId", claimId)
            .getResultList();
    }

    public Conversation add(Conversation conversation) {
        em.persist(conversation);
        return conversation;
    }
}
