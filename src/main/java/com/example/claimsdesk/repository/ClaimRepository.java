package com.example.claimsdesk.repository;

import com.example.claimsdesk.domain.Claim;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the Claim entity.
 */
@Repository
public interface ClaimRepository extends JpaRepository<Claim, Long> {
    @Query("select claim from Claim claim where claim.assignedAdjuster.login = ?#{authentication.name}")
    List<Claim> findByAssignedAdjusterIsCurrentUser();

    default Optional<Claim> findOneWithEagerRelationships(Long id) {
        return this.findOneWithToOneRelationships(id);
    }

    default List<Claim> findAllWithEagerRelationships() {
        return this.findAllWithToOneRelationships();
    }

    default Page<Claim> findAllWithEagerRelationships(Pageable pageable) {
        return this.findAllWithToOneRelationships(pageable);
    }

    @Query(
        value = "select claim from Claim claim left join fetch claim.assignedAdjuster left join fetch claim.policy",
        countQuery = "select count(claim) from Claim claim"
    )
    Page<Claim> findAllWithToOneRelationships(Pageable pageable);

    @Query("select claim from Claim claim left join fetch claim.assignedAdjuster left join fetch claim.policy")
    List<Claim> findAllWithToOneRelationships();

    @Query("select claim from Claim claim left join fetch claim.assignedAdjuster left join fetch claim.policy where claim.id =:id")
    Optional<Claim> findOneWithToOneRelationships(@Param("id") Long id);
}
