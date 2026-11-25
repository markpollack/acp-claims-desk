package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.agent.Actor;
import io.micronaut.security.authentication.Authentication;

/** The {@link Actor} of Micronaut's authenticated principal: its login and its {@code ROLE_*} roles from the JWT. */
final class Actors {

    private Actors() {}

    static Actor of(Authentication authentication) {
        return Actor.of(authentication.getName(), authentication.getRoles());
    }
}
