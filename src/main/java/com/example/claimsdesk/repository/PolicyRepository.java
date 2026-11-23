package com.example.claimsdesk.repository;

import com.example.claimsdesk.domain.Policy;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the Policy entity.
 */
@Repository
public interface PolicyRepository extends JpaRepository<Policy, Long> {
    default Optional<Policy> findOneWithEagerRelationships(Long id) {
        return this.findOneWithToOneRelationships(id);
    }

    default List<Policy> findAllWithEagerRelationships() {
        return this.findAllWithToOneRelationships();
    }

    default Page<Policy> findAllWithEagerRelationships(Pageable pageable) {
        return this.findAllWithToOneRelationships(pageable);
    }

    @Query(
        value = "select policy from Policy policy left join fetch policy.policyHolder",
        countQuery = "select count(policy) from Policy policy"
    )
    Page<Policy> findAllWithToOneRelationships(Pageable pageable);

    @Query("select policy from Policy policy left join fetch policy.policyHolder")
    List<Policy> findAllWithToOneRelationships();

    @Query("select policy from Policy policy left join fetch policy.policyHolder where policy.id =:id")
    Optional<Policy> findOneWithToOneRelationships(@Param("id") Long id);
}
