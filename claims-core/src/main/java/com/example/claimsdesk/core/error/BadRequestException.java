package com.example.claimsdesk.core.error;

/**
 * A request the core refuses as invalid: HTTP 400, with the client's alert ({@code error.<errorKey>} for
 * {@code entityName}). JHipster's client shows the alert from the {@code X-claimsdesk-error} and
 * {@code X-claimsdesk-params} headers; see the HTTP contract.
 */
public class BadRequestException extends RuntimeException {

    private final String entityName;
    private final String errorKey;

    public BadRequestException(String message, String entityName, String errorKey) {
        super(message);
        this.entityName = entityName;
        this.errorKey = errorKey;
    }

    public String entityName() {
        return entityName;
    }

    public String errorKey() {
        return errorKey;
    }
}
