package com.example.claimsdesk.core.users;

import com.example.claimsdesk.core.domain.User;

/**
 * The account e-mails: activation after registering, a new account created by an administrator, and a password reset.
 * The application sends them with its own mail support and templates; the core decides when.
 */
public interface AccountMail {
    void sendActivationEmail(User user);

    void sendCreationEmail(User user);

    void sendPasswordResetMail(User user);
}
