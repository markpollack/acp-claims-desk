package com.example.claimsdesk.core;

import java.util.List;
import java.util.function.Function;

/**
 * One page of a list and the total across all pages. The application turns it into the response body and the
 * {@code X-Total-Count} and {@code Link} headers.
 */
public record Page<T>(List<T> content, long total, PageRequest request) {
    public Page {
        content = List.copyOf(content);
    }

    public <R> Page<R> map(Function<? super T, ? extends R> mapper) {
        return new Page<>(content.stream().<R>map(mapper).toList(), total, request);
    }
}
