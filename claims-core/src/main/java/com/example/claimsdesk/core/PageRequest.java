package com.example.claimsdesk.core;

import java.util.List;

/**
 * A page of a list, as the client asks for it: {@code ?page=0&size=20&sort=login,asc}. Each application reads its own
 * query parameters into this; the core's repositories read it.
 *
 * @param page the page, from 0
 * @param size how many on a page
 * @param sort the order, first key first
 */
public record PageRequest(int page, int size, List<Order> sort) {
    /** One sort key: an entity attribute, ascending or descending. */
    public record Order(String property, boolean ascending) {}

    public PageRequest {
        sort = sort == null ? List.of() : List.copyOf(sort);
    }

    /** Whether every sort key is one of the allowed properties. */
    public boolean sortsOnlyBy(List<String> allowed) {
        return sort.stream().map(Order::property).allMatch(allowed::contains);
    }
}
