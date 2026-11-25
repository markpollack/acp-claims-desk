package com.example.claimsdesk.micronaut;

import io.micronaut.core.order.Ordered;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.MutableHttpResponse;
import io.micronaut.http.annotation.ResponseFilter;
import io.micronaut.http.annotation.ServerFilter;
import io.micronaut.http.filter.ServerFilterPhase;

/**
 * Every answer's security headers, as the Spring Boot app sends them and in its order (before the content type), and
 * its status line without a reason phrase.
 */
@ServerFilter(ServerFilter.MATCH_ALL_PATTERN)
class Responses implements Ordered {

    @ResponseFilter
    void headers(MutableHttpResponse<?> response) {
        response.status(response.code(), "");
        var contentType = response.getContentType();
        contentType.ifPresent(type -> response.getHeaders().remove(HttpHeaders.CONTENT_TYPE));
        response.header("X-Content-Type-Options", "nosniff");
        response.header("X-XSS-Protection", "0");
        response.header("X-Frame-Options", "SAMEORIGIN");
        response.header(
            "Content-Security-Policy",
            "default-src 'self'; frame-src 'self' data:; script-src 'self' 'unsafe-inline' 'unsafe-eval' https://storage.googleapis.com; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self' data:"
        );
        response.header("Referrer-Policy", "strict-origin-when-cross-origin");
        response.header(
            "Permissions-Policy",
            "camera=(), fullscreen=(self), geolocation=(), gyroscope=(), magnetometer=(), microphone=(), midi=(), payment=(), sync-xhr=()"
        );
        contentType.ifPresent(response::contentType);
    }

    /** Outside the security filter, so its refusals get the headers too. */
    @Override
    public int getOrder() {
        return ServerFilterPhase.FIRST.order();
    }
}
