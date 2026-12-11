package com.paulocao.jobtrack.common;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * A stable JSON shape for paged results. The JSON layout of Spring's own Page
 * type isn't guaranteed to stay the same between versions.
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
