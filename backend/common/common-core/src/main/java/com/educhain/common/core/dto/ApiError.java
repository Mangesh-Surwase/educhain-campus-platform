package com.educhain.common.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.educhain.common.core.exception.ErrorCode;

import java.util.List;

/**
 * Standard error payload inside {@link ApiResponse} when {@code success} is false.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
        String code,
        String message,
        List<ErrorDetail> details
) {
    public static ApiError of(ErrorCode errorCode, String message) {
        return new ApiError(errorCode.name(), message, List.of());
    }

    public static ApiError of(ErrorCode errorCode, String message, List<ErrorDetail> details) {
        return new ApiError(errorCode.name(), message, details == null ? List.of() : details);
    }
}
