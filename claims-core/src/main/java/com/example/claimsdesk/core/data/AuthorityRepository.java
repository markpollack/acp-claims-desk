package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.Authority;
import jakarta.persistence.EntityManager;

/** Data access for {@link Authority}, whose id is its name. */
public class AuthorityRepository extends JpaRepository<Authority, String> {

    public AuthorityRepository(EntityManager em) {
        super(em, Authority.class);
    }

    /** An authority's id is assigned (its name): it is new if no row has that name yet. */
    @Override
    protected boolean isNew(Authority authority) {
        return authority.getName() == null || (!em.contains(authority) && em.find(Authority.class, authority.getName()) == null);
    }
}
