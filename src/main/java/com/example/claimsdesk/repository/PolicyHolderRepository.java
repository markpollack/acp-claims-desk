package com.example.claimsdesk.repository;

import com.example.claimsdesk.domain.PolicyHolder;
import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the PolicyHolder entity.
 */
@SuppressWarnings("unused")
@Repository
public interface PolicyHolderRepository extends JpaRepository<PolicyHolder, Long> {}
