package com.educhain.common.core.dto;

/**
 * Field-level validation or business error detail.
 */
public record ErrorDetail(
        String field,
        String issue
) {
}
