package com.example.claimsdesk.agent;

import java.util.List;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * The person acting: their login and roles. The application always takes it from the server's authenticated
 * principal; nothing the browser sends becomes the actor.
 */
public record Actor(String login, List<String> authorities) {
    public static Actor of(Authentication authentication) {
        return new Actor(
            authentication.getName(),
            authentication
                .getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .sorted()
                .toList()
        );
    }

    public boolean isSupervisor() {
        return authorities.contains("ROLE_SUPERVISOR");
    }

    public boolean isAdjuster() {
        return authorities.contains("ROLE_ADJUSTER");
    }

    public Map<String, Object> toMap() {
        return Map.of("login", login, "authorities", authorities);
    }

    /** The actor from its {@code _meta} form, as {@link #toMap()} writes it. */
    @SuppressWarnings("unchecked")
    public static Actor fromMap(Object value) {
        if (value instanceof Map<?, ?> map && map.get("login") instanceof String login && map.get("authorities") instanceof List<?> roles) {
            return new Actor(login, ((List<Object>) roles).stream().map(String::valueOf).toList());
        }
        throw new IllegalArgumentException("Not an actor: " + value);
    }
}
