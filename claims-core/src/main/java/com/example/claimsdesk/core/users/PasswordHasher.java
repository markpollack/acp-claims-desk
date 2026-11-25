package com.example.claimsdesk.core.users;

/**
 * Checks a password at sign-in. Every application uses BCrypt, because they share the users' rows: the stored
 * {@code password_hash} is a 60-character {@code $2a$10$...} BCrypt hash (see the HTTP contract).
 */
public interface PasswordHasher {
    boolean matches(String rawPassword, String hash);
}
