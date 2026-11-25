package com.example.claimsdesk.core;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.error.ForbiddenException;

/**
 * Who may call what, by role, checked in the core so every application refuses the same people. Each application also
 * guards its routes, but the core does not rely on it.
 */
public final class Roles {

    private Roles() {}

    /** @throws ForbiddenException unless the actor is an adjuster or a supervisor */
    public static void requireClaimsDesk(Actor actor) {
        if (!actor.isAdjuster() && !actor.isSupervisor()) {
            throw new ForbiddenException("Needs " + AuthoritiesConstants.ADJUSTER + " or " + AuthoritiesConstants.SUPERVISOR);
        }
    }
}
