package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.AuthoritiesConstants;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Singleton;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;

/**
 * Who may call which route, the Spring Boot app's rules in the same order, the first that matches deciding: bodiless
 * 401 for no token, bodiless 403 for a role the route does not allow (the HTTP contract, section 1). The core checks
 * the roles again; these rules decide only these refusals.
 */
@Singleton
class RouteRules {

    private static final Set<String> ANYONE = null;
    private static final Set<String> SIGNED_IN = Set.of();
    private static final Set<String> CLAIMS_DESK = Set.of(AuthoritiesConstants.ADJUSTER, AuthoritiesConstants.SUPERVISOR);

    private record Rule(String method, Pattern path, Set<String> roles) {
        boolean matches(String requestMethod, String requestPath) {
            return (method == null || method.equals(requestMethod)) && path.matcher(requestPath).matches();
        }
    }

    private static final List<Rule> RULES = List.of(
        rule("POST", "/api/authenticate", ANYONE),
        rule("GET", "/api/authenticate", ANYONE),
        rule("GET", "/api/me/events", CLAIMS_DESK),
        rule("GET", "/api/claims/waiting", CLAIMS_DESK),
        rule(null, "/api/claims/[^/]+/(conversation(/.*)?|approval|timeline|particulars)", CLAIMS_DESK),
        rule("GET", "/api/claims(/.*)?", CLAIMS_DESK),
        rule(null, "/api/claims(/.*)?", Set.of(AuthoritiesConstants.SUPERVISOR)),
        rule(null, "/api(/.*)?", SIGNED_IN)
    );

    private final SecurityIdentity identity;

    RouteRules(SecurityIdentity identity) {
        this.identity = identity;
    }

    @ServerRequestFilter(preMatching = true)
    Response check(ContainerRequestContext request) {
        String path = request.getUriInfo().getPath();
        Rule rule = RULES.stream().filter(r -> r.matches(request.getMethod(), path)).findFirst().orElse(null);
        if (rule == null || rule.roles() == ANYONE) {
            return null;
        }
        if (identity.isAnonymous()) {
            String metadata = request.getUriInfo().getBaseUri().resolve("/.well-known/oauth-protected-resource").toString();
            return Response.status(401).header("WWW-Authenticate", "Bearer resource_metadata=\"" + metadata + "\"").build();
        }
        if (!rule.roles().isEmpty() && rule.roles().stream().noneMatch(identity::hasRole)) {
            return Response.status(403)
                .header(
                    "WWW-Authenticate",
                    "Bearer error=\"insufficient_scope\", error_description=\"The request requires higher privileges than provided by the access token.\", error_uri=\"https://tools.ietf.org/html/rfc6750#section-3.1\""
                )
                .build();
        }
        return null;
    }

    private static Rule rule(String method, String path, Set<String> roles) {
        return new Rule(method, Pattern.compile(path), roles);
    }
}
