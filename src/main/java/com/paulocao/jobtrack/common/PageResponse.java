package com.paulocao.jobtrack.common;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * A stable JSON shape for paged results. Returning Spring's Page object
 * directly works, but its JSON layout isn't guaranteed to stay the same
 * between versions, so APIs usually wrap it like this.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
