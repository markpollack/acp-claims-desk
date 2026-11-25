package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.Page;
import com.example.claimsdesk.core.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.web.util.PaginationUtil;

/** Spring MVC's paging ({@code ?page=&size=&sort=}, read into a {@link Pageable}) to the core's, and back to headers. */
final class Pages {

    private Pages() {}

    static PageRequest request(Pageable pageable) {
        return new PageRequest(
            pageable.getPageNumber(),
            pageable.getPageSize(),
            pageable
                .getSort()
                .stream()
                .map(order -> new PageRequest.Order(order.getProperty(), order.isAscending()))
                .toList()
        );
    }

    /** {@code X-Total-Count} and {@code Link}, as JHipster writes them. */
    static HttpHeaders headers(Page<?> page, Pageable pageable) {
        return PaginationUtil.generatePaginationHttpHeaders(
            ServletUriComponentsBuilder.fromCurrentRequest(),
            new PageImpl<>(page.content(), pageable, page.total())
        );
    }
}
