package com.example.claimsdesk.core.error;

/** The person may not do this: HTTP 403. The core decides it from the {@code Actor}, never from what the browser says. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
