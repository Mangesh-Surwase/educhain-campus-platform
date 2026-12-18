package com.educhain.common.core.dto;

import com.educhain.common.core.context.CorrelationIdHolder;
import com.educhain.common.core.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * Standard API response envelope enforced across all EduChain microservices (Section 12.1 / 12.2).
 *
 * @param <T> response data payload type
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        T data,
        PageMeta meta,
        ApiError error,
        Instant timestamp,
        String correlationId
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null, null, Instant.now(), CorrelationIdHolder.get());
    }

    public static ApiResponse<Void> okMessage() {
        return new ApiResponse<>(true, null, null, null, Instant.now(), CorrelationIdHolder.get());
    }

    public static <T> ApiResponse<T> paged(T data, PageMeta meta) {
        return new ApiResponse<>(true, data, meta, null, Instant.now(), CorrelationIdHolder.get());
    }

    public static <T> ApiResponse<T> fail(ErrorCode code, String message) {
        return fail(code, message, List.of());
    }

    public static <T> ApiResponse<T> fail(ErrorCode code, String message, List<ErrorDetail> details) {
        return new ApiResponse<>(
                false,
                null,
                null,
                ApiError.of(code, message, details),
                Instant.now(),
                CorrelationIdHolder.get()
        );
    }
}
