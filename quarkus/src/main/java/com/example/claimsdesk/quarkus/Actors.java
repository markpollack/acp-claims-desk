package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.agent.Actor;
import io.quarkus.security.identity.SecurityIdentity;
import java.util.List;

/** The {@link Actor} of Quarkus's authenticated identity: the JWT's subject, and its {@code auth} claim's roles. */
final class Actors {

    private Actors() {}

    static Actor of(SecurityIdentity identity) {
        return Actor.of(identity.getPrincipal().getName(), List.copyOf(identity.getRoles()));
    }
}
