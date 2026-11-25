package com.example.claimsdesk.web.rest.errors;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The core's {@code AccountException} as the client sees it: 400, title {@code Account resource request invalid}. */
@ResponseStatus(value = HttpStatus.BAD_REQUEST, reason = "Account resource request invalid")
public class AccountResourceException extends RuntimeException {

    public AccountResourceException(String message) {
        super(message);
    }
}
