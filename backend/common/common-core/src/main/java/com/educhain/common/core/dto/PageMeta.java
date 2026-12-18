package com.educhain.common.core.dto;

/**
 * Pagination metadata included in paged {@link ApiResponse} envelopes.
 */
public record PageMeta(
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
