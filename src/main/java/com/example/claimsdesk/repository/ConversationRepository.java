package com.example.claimsdesk.repository;

import com.example.claimsdesk.domain.Conversation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the Conversation entity.
 *
 * When extending this class, extend ConversationRepositoryWithBagRelationships too.
 * For more information refer to https://github.com/jhipster/generator-jhipster/issues/17990.
 */
@Repository
public interface ConversationRepository extends ConversationRepositoryWithBagRelationships, JpaRepository<Conversation, Long> {
    default Optional<Conversation> findOneWithEagerRelationships(Long id) {
        return this.fetchBagRelationships(this.findOneWithToOneRelationships(id));
    }

    default List<Conversation> findAllWithEagerRelationships() {
        return this.fetchBagRelationships(this.findAllWithToOneRelationships());
    }

    default Page<Conversation> findAllWithEagerRelationships(Pageable pageable) {
        return this.fetchBagRelationships(this.findAllWithToOneRelationships(pageable));
    }

    @Query(
        value = "select conversation from Conversation conversation left join fetch conversation.claim",
        countQuery = "select count(conversation) from Conversation conversation"
    )
    Page<Conversation> findAllWithToOneRelationships(Pageable pageable);

    @Query("select conversation from Conversation conversation left join fetch conversation.claim")
    List<Conversation> findAllWithToOneRelationships();

    @Query("select conversation from Conversation conversation left join fetch conversation.claim where conversation.id =:id")
    Optional<Conversation> findOneWithToOneRelationships(@Param("id") Long id);
}
