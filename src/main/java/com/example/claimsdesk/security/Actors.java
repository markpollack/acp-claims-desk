package com.example.claimsdesk.security;

import com.example.claimsdesk.agent.Actor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/** The {@link Actor} of Spring Security's authenticated principal: its login and its {@code ROLE_*} authorities. */
public final class Actors {

    private Actors() {}

    public static Actor of(Authentication authentication) {
        return Actor.of(authentication.getName(), authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
    }
}
