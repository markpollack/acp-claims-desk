package com.example.claimsdesk.core.users;

/**
 * Hashes and checks passwords. Every application uses BCrypt with the same strength, because they share the users'
 * rows: the stored {@code password_hash} is a 60-character {@code $2a$10$...} BCrypt hash (see the HTTP contract).
 */
public interface PasswordHasher {
    String encode(String rawPassword);

    boolean matches(String rawPassword, String hash);
}
