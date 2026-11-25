package com.example.claimsdesk.web.rest.errors;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The core's {@code NotFoundException} as the client sees it: 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class NotFoundAlertException extends RuntimeException {

    public NotFoundAlertException(String message) {
        super(message);
    }
}
