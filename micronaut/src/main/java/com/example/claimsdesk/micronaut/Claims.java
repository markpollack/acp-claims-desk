package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.agent.Actor;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import java.util.Map;

/**
 * The five sample claims, by the ids the Spring Boot app's dev data gives them, with their policy and assigned
 * adjuster. No database: the assigned adjuster or a supervisor may chat about a claim, and nobody else.
 */
final class Claims {

    record Claim(long id, String claimNumber, String policyNumber, String adjuster) {}

    private static final Map<Long, Claim> CLAIMS = Map.of(
        1L,
        new Claim(1, "CLM-2026-0001", "HG-204871", "bob"),
        2L,
        new Claim(2, "CLM-2026-0002", "HG-311502", "doug"),
        3L,
        new Claim(3, "CLM-2026-0003", "HG-118940", "bob"),
        4L,
        new Claim(4, "CLM-2026-0004", "HG-275366", "doug"),
        5L,
        new Claim(5, "CLM-2026-0005", "HG-402117", "bob")
    );

    private Claims() {}

    /** The claim, if the actor may see it: 404 if there is no such claim, 403 if it is not theirs. */
    static Claim claim(long id, Actor actor) {
        Claim claim = CLAIMS.get(id);
        if (claim == null) {
            throw new HttpStatusException(HttpStatus.NOT_FOUND, "No such claim");
        }
        if (!actor.isSupervisor() && !(actor.isAdjuster() && claim.adjuster().equals(actor.login()))) {
            throw new HttpStatusException(HttpStatus.FORBIDDEN, "Not your claim");
        }
        return claim;
    }
}
