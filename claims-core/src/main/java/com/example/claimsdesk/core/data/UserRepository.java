package com.example.claimsdesk.core.data;

import com.example.claimsdesk.core.domain.User;
import jakarta.persistence.EntityManager;
import java.util.Optional;

/** Data access for {@link User}, on the application's {@link EntityManager}. */
public class UserRepository {

    private final EntityManager em;

    public UserRepository(EntityManager em) {
        this.em = em;
    }

    public Optional<User> findOneByLogin(String login) {
        return em
            .createQuery("select u from User u where u.login = :login", User.class)
            .setParameter("login", login)
            .getResultList()
            .stream()
            .findFirst();
    }

    /** The user with their authorities. No row limit on a query that fetches a collection (Hibernate 6.6 would apply it to the rows). */
    public Optional<User> findOneWithAuthoritiesByLogin(String login) {
        return em
            .createQuery("select u from User u left join fetch u.authorities where u.login = :login", User.class)
            .setParameter("login", login)
            .getResultList()
            .stream()
            .findFirst();
    }

    /** The user with their authorities. No row limit on a query that fetches a collection (Hibernate 6.6 would apply it to the rows). */
    public Optional<User> findOneWithAuthoritiesByEmailIgnoreCase(String email) {
        return em
            .createQuery("select u from User u left join fetch u.authorities where lower(u.email) = lower(:email)", User.class)
            .setParameter("email", email)
            .getResultList()
            .stream()
            .findFirst();
    }
}
