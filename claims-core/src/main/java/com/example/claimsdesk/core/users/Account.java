package com.example.claimsdesk.core.users;

import java.time.Instant;
import java.util.Set;

/** A person's own account, as {@code GET /api/account} answers it; the client reads the login, name and roles. */
public record Account(
    Long id,
    String login,
    String firstName,
    String lastName,
    String email,
    String imageUrl,
    boolean activated,
    String langKey,
    String createdBy,
    Instant createdDate,
    String lastModifiedBy,
    Instant lastModifiedDate,
    Set<String> authorities
) {}
