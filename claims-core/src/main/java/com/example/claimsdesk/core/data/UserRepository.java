package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.Page;
import com.example.claimsdesk.core.PageRequest;
import com.example.claimsdesk.core.domain.User;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Data access for {@link User}. */
public class UserRepository extends JpaRepository<User, Long> {

    public UserRepository(EntityManager em) {
        super(em, User.class);
    }

    public Optional<User> findOneByLogin(String login) {
        return single(em.createQuery("select u from User u where u.login = :login", User.class).setParameter("login", login));
    }

    public Optional<User> findOneWithAuthoritiesByLogin(String login) {
        return single(
            em
                .createQuery("select u from User u left join fetch u.authorities where u.login = :login", User.class)
                .setParameter("login", login)
        );
    }

    public Optional<User> findOneByEmailIgnoreCase(String email) {
        return email == null
            ? Optional.empty()
            : single(em.createQuery("select u from User u where lower(u.email) = lower(:email)", User.class).setParameter("email", email));
    }

    public Optional<User> findOneWithAuthoritiesByEmailIgnoreCase(String email) {
        return single(
            em
                .createQuery("select u from User u left join fetch u.authorities where lower(u.email) = lower(:email)", User.class)
                .setParameter("email", email)
        );
    }

    public Optional<User> findOneByActivationKey(String activationKey) {
        return single(em.createQuery("select u from User u where u.activationKey = :key", User.class).setParameter("key", activationKey));
    }

    public Optional<User> findOneByResetKey(String resetKey) {
        return single(em.createQuery("select u from User u where u.resetKey = :key", User.class).setParameter("key", resetKey));
    }

    /** Users who never activated their registration, registered before the given time. */
    public List<User> findAllByActivatedIsFalseAndActivationKeyIsNotNullAndCreatedDateBefore(Instant dateTime) {
        return em
            .createQuery(
                "select u from User u where u.activated = false and u.activationKey is not null and u.createdDate < :dateTime",
                User.class
            )
            .setParameter("dateTime", dateTime)
            .getResultList();
    }

    /** A page of the activated users. */
    public Page<User> findAllByIdNotNullAndActivatedIsTrue(PageRequest request) {
        return page(request, (cb, root) -> cb.and(cb.isNotNull(root.get("id")), cb.isTrue(root.get("activated"))));
    }
}
