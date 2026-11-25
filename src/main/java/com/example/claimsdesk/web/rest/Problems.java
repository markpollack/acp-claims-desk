package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.error.ForbiddenException;
import com.example.claimsdesk.core.error.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * The core's refusals as the client reads them: RFC 7807 problems, {@code application/problem+json}, with the
 * {@code message} key and {@code path} the client shows (the HTTP contract, section 1). The conversation's and the
 * approval's own answers are in their resources.
 */
@RestControllerAdvice
public class Problems {

    private static final String TYPE = "https://www.jhipster.tech/problem/problem-with-message";
    private static final String CONSTRAINT_VIOLATION = "https://www.jhipster.tech/problem/constraint-violation";

    public record FieldError(String objectName, String field, String message) {}

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> notFound(NotFoundException e, HttpServletRequest request) {
        return problem(404, null, e.getMessage(), TYPE, "error.http.404", request, Map.of());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> forbidden(ForbiddenException e, HttpServletRequest request) {
        return problem(403, "Forbidden", e.getMessage(), TYPE, "error.http.403", request, Map.of());
    }

    @ExceptionHandler
    ResponseEntity<Map<String, Object>> badCredentials(BadCredentialsException e, HttpServletRequest request) {
        return problem(401, "Unauthorized", e.getMessage(), TYPE, "error.http.401", request, Map.of());
    }

    /** A request body that fails Bean Validation: 400, with each field's message. */
    @ExceptionHandler
    ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException e, HttpServletRequest request) {
        List<FieldError> fieldErrors = e
            .getBindingResult()
            .getFieldErrors()
            .stream()
            .map(f -> new FieldError(f.getObjectName(), f.getField(), f.getDefaultMessage()))
            .toList();
        String detail = fieldErrors.stream().map(f -> f.field() + ": " + f.message()).collect(Collectors.joining(", "));
        return problem(400, "Method argument not valid", detail, CONSTRAINT_VIOLATION, "error.validation", request, Map.of("fieldErrors", fieldErrors));
    }

    /** A problem body. {@code title} null leaves it out. */
    private static ResponseEntity<Map<String, Object>> problem(
        int status,
        String title,
        String detail,
        String type,
        String message,
        HttpServletRequest request,
        Map<String, Object> more
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("detail", detail);
        body.put("instance", request.getRequestURI());
        body.put("status", status);
        if (title != null) {
            body.put("title", title);
        }
        body.put("type", type);
        body.put("message", message);
        body.put("path", request.getRequestURI());
        body.putAll(more);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }
}
