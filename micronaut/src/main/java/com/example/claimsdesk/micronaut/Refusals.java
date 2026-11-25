package com.example.claimsdesk.micronaut;

import io.micronaut.context.annotation.Replaces;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MutableHttpResponse;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import io.micronaut.security.authentication.AuthorizationException;
import io.micronaut.security.authentication.DefaultAuthorizationExceptionHandler;
import jakarta.inject.Singleton;

/**
 * The route rules' refusals, bodiless as the contract has them: 401 with a {@code Bearer} challenge when no valid
 * token was sent, 403 {@code insufficient_scope} when the person's roles do not reach the route.
 */
@Singleton
@Replaces(DefaultAuthorizationExceptionHandler.class)
class Refusals implements ExceptionHandler<AuthorizationException, MutableHttpResponse<?>> {

    @Override
    public MutableHttpResponse<?> handle(HttpRequest request, AuthorizationException refusal) {
        if (refusal.isForbidden()) {
            return HttpResponse.status(HttpStatus.FORBIDDEN).header(
                HttpHeaders.WWW_AUTHENTICATE,
                "Bearer error=\"insufficient_scope\", error_description=\"The request requires higher privileges than provided by the access token.\", error_uri=\"https://tools.ietf.org/html/rfc6750#section-3.1\""
            );
        }
        String host = request.getHeaders().get(HttpHeaders.HOST);
        return HttpResponse.status(HttpStatus.UNAUTHORIZED).header(
            HttpHeaders.WWW_AUTHENTICATE,
            "Bearer resource_metadata=\"http://" + host + "/.well-known/oauth-protected-resource\""
        );
    }
}
