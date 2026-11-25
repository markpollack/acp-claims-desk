package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.error.ForbiddenException;
import com.example.claimsdesk.core.error.NotFoundException;
import com.example.claimsdesk.core.users.AccountException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path.Node;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/**
 * The core's refusals as the client reads them: RFC 7807 problems, {@code application/problem+json}, with JHipster's
 * {@code message} and {@code path} (the HTTP contract, section 1). The conversation's and the approval's own answers
 * are in their resources.
 */
class Problems {

    static final String TYPE = "https://www.jhipster.tech/problem/problem-with-message";
    private static final String CONSTRAINT_VIOLATION = "https://www.jhipster.tech/problem/constraint-violation";

    record FieldError(String field, String message, String objectName) {}

    @ServerExceptionMapper
    Response notFound(NotFoundException e, UriInfo uri) {
        return problem(404, null, e.getMessage(), TYPE, "error.http.404", uri, Map.of());
    }

    @ServerExceptionMapper
    Response forbidden(ForbiddenException e, UriInfo uri) {
        return problem(403, "Forbidden", e.getMessage(), TYPE, "error.http.403", uri, Map.of());
    }

    @ServerExceptionMapper
    Response account(AccountException e, UriInfo uri) {
        return problem(400, "Account resource request invalid", e.getMessage(), TYPE, "error.http.400", uri, Map.of());
    }

    @ServerExceptionMapper
    Response badCredentials(AuthenticateResource.BadCredentials e, UriInfo uri) {
        return problem(401, "Unauthorized", e.getMessage(), TYPE, "error.http.401", uri, Map.of());
    }

    /** A request body that fails Bean Validation: 400, with each field's message. */
    @ServerExceptionMapper
    Response invalid(ConstraintViolationException e, UriInfo uri) {
        List<FieldError> fieldErrors = e
            .getConstraintViolations()
            .stream()
            .map(v -> new FieldError(field(v), v.getMessage(), objectName(v)))
            .toList();
        return problem(400, "Method argument not valid", e.getMessage(), CONSTRAINT_VIOLATION, "error.validation", uri, Map.of("fieldErrors", fieldErrors));
    }

    /** A problem body in the Spring Boot app's property order. {@code title} null leaves it out. */
    static Response problem(int status, String title, String detail, String type, String message, UriInfo uri, Map<String, Object> more) {
        String path = "/" + uri.getPath().replaceFirst("^/", "");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("detail", detail);
        body.put("instance", path);
        body.put("status", status);
        if (title != null) {
            body.put("title", title);
        }
        body.put("type", type);
        body.put("message", message);
        body.put("path", path);
        body.putAll(more);
        return Response.status(status).type("application/problem+json").entity(body).build();
    }

    private static String field(ConstraintViolation<?> violation) {
        String field = null;
        for (Node node : violation.getPropertyPath()) {
            field = node.getName();
        }
        return field;
    }

    /** The body's type, as Spring names the object it validates: {@code policyHolder}, {@code loginVM}. */
    private static String objectName(ConstraintViolation<?> violation) {
        String name = violation.getLeafBean() == null ? "object" : violation.getLeafBean().getClass().getSimpleName();
        name = name.replaceFirst("DTO$", "");
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }
}
