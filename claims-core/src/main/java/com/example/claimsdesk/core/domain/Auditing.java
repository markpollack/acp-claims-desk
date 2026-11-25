package com.example.claimsdesk.core.domain;

import com.example.claimsdesk.core.Constants;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Fills an {@link AbstractAuditingEntity}'s audit fields, as a JPA entity listener: on insert, who and when it was
 * created (unless already set) and last modified; on update, who and when it was last modified. Who is the login of the
 * person whose request this is, or {@code system} when there is none.
 *
 * <p>JPA makes its entity listeners itself, so the application tells this class, once at startup, how to find the
 * current login from its own security ({@link #currentLogin(Supplier)}).
 */
public class Auditing {

    private static volatile Supplier<Optional<String>> currentLogin = Optional::empty;

    /** Sets where the current login comes from; called once by the application as it starts. */
    public static void currentLogin(Supplier<Optional<String>> login) {
        currentLogin = login;
    }

    static String auditor() {
        return currentLogin.get().orElse(Constants.SYSTEM);
    }

    @PrePersist
    void created(AbstractAuditingEntity<?> entity) {
        Instant now = Instant.now();
        String auditor = auditor();
        if (entity.getCreatedBy() == null) {
            entity.setCreatedBy(auditor);
        }
        if (entity.getCreatedDate() == null) {
            entity.setCreatedDate(now);
        }
        entity.setLastModifiedBy(auditor);
        entity.setLastModifiedDate(now);
    }

    @PreUpdate
    void modified(AbstractAuditingEntity<?> entity) {
        entity.setLastModifiedBy(auditor());
        entity.setLastModifiedDate(Instant.now());
    }
}
