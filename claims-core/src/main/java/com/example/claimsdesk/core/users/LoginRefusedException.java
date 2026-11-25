package com.example.claimsdesk.core.users;

/** The login cannot sign in: no such user, not activated, or a wrong password. The application answers 401. */
public class LoginRefusedException extends RuntimeException {

    public LoginRefusedException(String message) {
        super(message);
    }
}
