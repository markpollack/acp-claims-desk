package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.spec.AcpCaller;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The person acting: their login and roles ({@code ROLE_ADJUSTER}, {@code ROLE_SUPERVISOR}). Each application builds
 * it from its own server's authenticated principal; nothing the browser sends becomes the actor. Over ACP it travels
 * as the SDK's {@link AcpCaller}: the login is the caller's id, and the roles its {@value #AUTHORITIES} attribute.
 */
public record Actor(String login, List<String> authorities) {
    /** The caller attribute that holds the roles. */
    public static final String AUTHORITIES = "authorities";

    /** The actor with the principal's {@code ROLE_*} authorities only, sorted. */
    public static Actor of(String login, Collection<String> authorities) {
        return new Actor(
            login,
            authorities
                .stream()
                .filter(a -> a.startsWith("ROLE_"))
                .sorted()
                .toList()
        );
    }

    /** The actor a caller names: its id, and the roles in its {@value #AUTHORITIES} attribute, if any. */
    public static Actor of(AcpCaller caller) {
        Object roles = caller.attributes().get(AUTHORITIES);
        List<String> authorities = roles instanceof Collection<?> list ? list.stream().map(String::valueOf).toList() : List.of();
        return of(caller.id(), authorities);
    }

    public boolean isSupervisor() {
        return authorities.contains("ROLE_SUPERVISOR");
    }

    public boolean isAdjuster() {
        return authorities.contains("ROLE_ADJUSTER");
    }

    /** The actor as the caller of an ACP request: the login, and the roles as an attribute. */
    public AcpCaller toCaller() {
        return new AcpCaller(login, null, Map.of(AUTHORITIES, authorities));
    }
}
