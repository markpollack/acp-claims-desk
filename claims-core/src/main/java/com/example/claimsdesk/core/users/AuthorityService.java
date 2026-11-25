package com.example.claimsdesk.core.users;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.AuthoritiesConstants;
import com.example.claimsdesk.core.Roles;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.AuthorityRepository;
import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.error.BadRequestException;
import java.util.List;
import java.util.Optional;

/** The authorities (roles) behind {@code /api/authorities}: administrators only. */
public class AuthorityService {

    public static final String ENTITY_NAME = "adminAuthority";

    private final Transactions tx;
    private final AuthorityRepository authorityRepository;

    public AuthorityService(Transactions tx, AuthorityRepository authorityRepository) {
        this.tx = tx;
        this.authorityRepository = authorityRepository;
    }

    /** @throws BadRequestException {@code idexists} if an authority has the name */
    public Authority create(Authority authority, Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        return tx.write(() -> {
            if (authorityRepository.existsById(authority.getName())) {
                throw new BadRequestException("authority already exists", ENTITY_NAME, "idexists");
            }
            return authorityRepository.save(authority);
        });
    }

    public List<Authority> all(Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        return tx.read(authorityRepository::findAll);
    }

    public Optional<Authority> one(String name, Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        return tx.read(() -> authorityRepository.findById(name));
    }

    public void delete(String name, Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        tx.run(() -> authorityRepository.deleteById(name));
    }
}
