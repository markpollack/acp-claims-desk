package com.example.claimsdesk.core.users;

/** An account request the core refuses: HTTP 400, title {@code Account resource request invalid}. */
public class AccountException extends RuntimeException {

    public AccountException(String message) {
        super(message);
    }
}
