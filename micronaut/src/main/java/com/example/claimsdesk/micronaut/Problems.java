package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.core.error.BadRequestException;
import com.example.claimsdesk.core.error.ForbiddenException;
import com.example.claimsdesk.core.error.NotFoundException;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Error;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.beans.Introspector;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

/**
 * The core's refusals as the client reads them: RFC 7807 problems with JHipster's {@code message} key, exactly as the
 * Spring Boot app writes them (HTTP contract, section 1). The conversation endpoints answer their own way
 * ({@link ConversationController}).
 */
@Controller
class Problems {

    static final String PROBLEM = "application/problem+json";
    private static final String TYPE = "https://www.jhipster.tech/problem/";

    /** An entity the request names that is not there: 404, as Spring answers an empty {@code Optional}. */
    static class Missing extends RuntimeException {}

    @Error(global = true, exception = NotFoundException.class)
    HttpResponse<Map<String, Object>> notFound(HttpRequest<?> request, NotFoundException e) {
        return problem(request, HttpStatus.NOT_FOUND, null, e.getMessage(), Map.of());
    }

    @Error(global = true, exception = Missing.class)
    HttpResponse<Map<String, Object>> missing(HttpRequest<?> request) {
        return problem(request, HttpStatus.NOT_FOUND, "Not Found", "404 NOT_FOUND", Map.of());
    }

    @Error(global = true, exception = ForbiddenException.class)
    HttpResponse<Map<String, Object>> forbidden(HttpRequest<?> request, ForbiddenException e) {
        return problem(request, HttpStatus.FORBIDDEN, "Forbidden", e.getMessage(), Map.of());
    }

    /** Spring's {@code BadRequestAlertException}, its {@code detail} included. */
    @Error(global = true, exception = BadRequestException.class)
    HttpResponse<Map<String, Object>> badRequest(HttpRequest<?> request, BadRequestException e) {
        String detail =
            "400 BAD_REQUEST, ProblemDetailWithCause[type='" +
            TYPE +
            "problem-with-message', title='Bad Request', status=400, detail='null', instance='null', properties='{message=error." +
            e.errorKey() +
            ", params=" +
            e.entityName() +
            "}']";
        var extra = new LinkedHashMap<String, Object>();
        extra.put("message", "error." + e.errorKey());
        extra.put("params", e.entityName());
        return problem(request, HttpStatus.BAD_REQUEST, "Bad Request", detail, extra);
    }

    @Error(global = true, exception = SignIn.BadCredentials.class)
    HttpResponse<Map<String, Object>> badCredentials(HttpRequest<?> request, SignIn.BadCredentials e) {
        return problem(request, HttpStatus.UNAUTHORIZED, "Unauthorized", e.getMessage(), Map.of());
    }

    /** A request body that fails Bean Validation: Spring's {@code MethodArgumentNotValidException} problem. */
    @Error(global = true, exception = ConstraintViolationException.class)
    HttpResponse<Map<String, Object>> invalid(HttpRequest<?> request, ConstraintViolationException e) {
        List<Map<String, Object>> fieldErrors = e
            .getConstraintViolations()
            .stream()
            .map(Problems::fieldError)
            .toList();
        var extra = new LinkedHashMap<String, Object>();
        extra.put("message", "error.validation");
        extra.put("fieldErrors", fieldErrors);
        return problem(
            request,
            HttpStatus.BAD_REQUEST,
            "Method argument not valid",
            "Validation failed: " + e.getMessage(),
            TYPE + "constraint-violation",
            extra
        );
    }

    private static Map<String, Object> fieldError(ConstraintViolation<?> violation) {
        List<Path.Node> nodes = StreamSupport.stream(violation.getPropertyPath().spliterator(), false).toList();
        var error = new LinkedHashMap<String, Object>();
        error.put("field", nodes.isEmpty() ? "" : nodes.getLast().getName());
        error.put("message", violation.getMessage());
        error.put("objectName", Introspector.decapitalize(violation.getLeafBean().getClass().getSimpleName()).replaceFirst("DTO$", ""));
        return error;
    }

    static HttpResponse<Map<String, Object>> problem(
        HttpRequest<?> request,
        HttpStatus status,
        String title,
        String detail,
        Map<String, Object> extra
    ) {
        return problem(request, status, title, detail, TYPE + "problem-with-message", extra);
    }

    /** The problem's fields in the order Spring writes them; {@code message} defaults to {@code error.http.<status>}. */
    private static HttpResponse<Map<String, Object>> problem(
        HttpRequest<?> request,
        HttpStatus status,
        String title,
        String detail,
        String type,
        Map<String, Object> extra
    ) {
        var body = new LinkedHashMap<String, Object>();
        if (detail != null) {
            body.put("detail", detail);
        }
        body.put("instance", request.getPath());
        body.put("status", status.getCode());
        if (title != null) {
            body.put("title", title);
        }
        body.put("type", type);
        body.put("message", extra.getOrDefault("message", "error.http." + status.getCode()));
        if (extra.containsKey("params")) {
            body.put("params", extra.get("params"));
        }
        body.put("path", request.getPath());
        if (extra.containsKey("fieldErrors")) {
            body.put("fieldErrors", extra.get("fieldErrors"));
        }
        return HttpResponse.<Map<String, Object>>status(status).contentType(PROBLEM).body(body);
    }
}
