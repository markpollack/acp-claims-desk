package com.example.claimsdesk.repository;

import com.example.claimsdesk.domain.ClaimNote;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the ClaimNote entity.
 */
@Repository
public interface ClaimNoteRepository extends JpaRepository<ClaimNote, Long> {
    default Optional<ClaimNote> findOneWithEagerRelationships(Long id) {
        return this.findOneWithToOneRelationships(id);
    }

    default List<ClaimNote> findAllWithEagerRelationships() {
        return this.findAllWithToOneRelationships();
    }

    default Page<ClaimNote> findAllWithEagerRelationships(Pageable pageable) {
        return this.findAllWithToOneRelationships(pageable);
    }

    @Query(
        value = "select claimNote from ClaimNote claimNote left join fetch claimNote.claim",
        countQuery = "select count(claimNote) from ClaimNote claimNote"
    )
    Page<ClaimNote> findAllWithToOneRelationships(Pageable pageable);

    @Query("select claimNote from ClaimNote claimNote left join fetch claimNote.claim")
    List<ClaimNote> findAllWithToOneRelationships();

    @Query("select claimNote from ClaimNote claimNote left join fetch claimNote.claim where claimNote.id =:id")
    Optional<ClaimNote> findOneWithToOneRelationships(@Param("id") Long id);
}
