package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Conversation;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;

/** Data access for {@link Conversation}: each with its claim and its participants. */
public class ConversationRepository extends JpaRepository<Conversation, Long> {

    public ConversationRepository(EntityManager em) {
        super(em, Conversation.class);
    }

    /** All of them, each with its claim and participants loaded, in id order. */
    public List<Conversation> findAllWithEagerRelationships() {
        return em
            .createQuery(
                "select distinct conversation from Conversation conversation left join fetch conversation.claim left join fetch conversation.participants order by conversation.id",
                Conversation.class
            )
            .getResultList();
    }

    /** One, with its claim and participants loaded. */
    public Optional<Conversation> findOneWithEagerRelationships(Long id) {
        return single(
            em
                .createQuery(
                    "select conversation from Conversation conversation left join fetch conversation.claim left join fetch conversation.participants where conversation.id = :id",
                    Conversation.class
                )
                .setParameter("id", id)
        );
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
}
