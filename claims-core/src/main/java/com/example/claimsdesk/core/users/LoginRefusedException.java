package com.example.claimsdesk.core.users;

/** The login cannot sign in: no such user, or not activated. The application answers 401 either way. */
public class LoginRefusedException extends RuntimeException {

    private final boolean notActivated;

    public LoginRefusedException(String message, boolean notActivated) {
        super(message);
        this.notActivated = notActivated;
    }

    /** Whether the user exists but has not activated their account. */
    public boolean notActivated() {
        return notActivated;
    }
}
