package com.ms1.ms1.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** Stable JSON envelope for paginated results (avoids serializing Spring Data's Page directly). */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
