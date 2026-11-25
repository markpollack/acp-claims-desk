package com.example.claimsdesk.core.error;

/** What was asked for does not exist: HTTP 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
