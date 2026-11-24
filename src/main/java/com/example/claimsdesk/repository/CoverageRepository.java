package com.example.claimsdesk.repository;

import com.example.claimsdesk.domain.Coverage;
import com.example.claimsdesk.domain.enumeration.Peril;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the Coverage entity.
 */
@Repository
public interface CoverageRepository extends JpaRepository<Coverage, Long> {
    /** The policy's coverage for one peril; none means the peril is not covered. */
    Optional<Coverage> findFirstByPolicyIdAndPeril(Long policyId, Peril peril);

    default Optional<Coverage> findOneWithEagerRelationships(Long id) {
        return this.findOneWithToOneRelationships(id);
    }

    default List<Coverage> findAllWithEagerRelationships() {
        return this.findAllWithToOneRelationships();
    }

    default Page<Coverage> findAllWithEagerRelationships(Pageable pageable) {
        return this.findAllWithToOneRelationships(pageable);
    }

    @Query(
        value = "select coverage from Coverage coverage left join fetch coverage.policy",
        countQuery = "select count(coverage) from Coverage coverage"
    )
    Page<Coverage> findAllWithToOneRelationships(Pageable pageable);

    @Query("select coverage from Coverage coverage left join fetch coverage.policy")
    List<Coverage> findAllWithToOneRelationships();

    @Query("select coverage from Coverage coverage left join fetch coverage.policy where coverage.id =:id")
    Optional<Coverage> findOneWithToOneRelationships(@Param("id") Long id);
}
