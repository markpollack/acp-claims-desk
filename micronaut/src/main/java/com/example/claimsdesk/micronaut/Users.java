package com.example.claimsdesk.micronaut;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpRequest;
import io.micronaut.security.authentication.AuthenticationFailureReason;
import io.micronaut.security.authentication.AuthenticationRequest;
import io.micronaut.security.authentication.AuthenticationResponse;
import io.micronaut.security.authentication.provider.HttpRequestAuthenticationProvider;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.Map;

/** A few fixed users, for HTTP Basic: bob and doug are adjusters, alice is the supervisor. Development only. */
@Singleton
class Users<B> implements HttpRequestAuthenticationProvider<B> {

    private static final Map<String, String> ROLES = Map.of("bob", "adjuster", "doug", "adjuster", "alice", "supervisor");

    @Override
    public AuthenticationResponse authenticate(@Nullable HttpRequest<B> request, AuthenticationRequest<String, String> authentication) {
        String role = ROLES.get(authentication.getIdentity());
        if (role == null || !"password".equals(authentication.getSecret())) {
            return AuthenticationResponse.failure(AuthenticationFailureReason.CREDENTIALS_DO_NOT_MATCH);
        }
        return AuthenticationResponse.success(authentication.getIdentity(), List.of(role));
    }
}
