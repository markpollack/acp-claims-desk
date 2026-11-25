package com.example.claimsdesk.core;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.error.ForbiddenException;

/**
 * Who may call what, by role, checked in the core so every application refuses the same people. Each application may
 * also guard its routes (Spring Security does), but the core does not rely on it.
 */
public final class Roles {

    private Roles() {}

    public static boolean has(Actor actor, String role) {
        return actor.authorities().contains(role);
    }

    /** @throws ForbiddenException unless the actor holds the role */
    public static void require(Actor actor, String role) {
        if (!has(actor, role)) {
            throw new ForbiddenException("Needs " + role);
        }
    }

    /** @throws ForbiddenException unless the actor is an adjuster or a supervisor */
    public static void requireClaimsDesk(Actor actor) {
        if (!actor.isAdjuster() && !actor.isSupervisor()) {
            throw new ForbiddenException("Needs " + AuthoritiesConstants.ADJUSTER + " or " + AuthoritiesConstants.SUPERVISOR);
        }
    }
}
