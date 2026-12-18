package com.educhain.common.core.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * Shared error codes and HTTP status mappings defined in Section 12.2 of the Master Spec.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    WRONG_PORTAL(HttpStatus.FORBIDDEN),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    CONFLICT(HttpStatus.CONFLICT),
    REQUEST_EXPIRED(HttpStatus.CONFLICT),
    INSUFFICIENT_CREDITS(HttpStatus.UNPROCESSABLE_ENTITY),
    SLOT_UNAVAILABLE(HttpStatus.CONFLICT),
    USER_BLOCKED(HttpStatus.FORBIDDEN),
    ACCOUNT_LOCKED(HttpStatus.FORBIDDEN),
    OTP_INVALID(HttpStatus.BAD_REQUEST),
    OTP_EXPIRED(HttpStatus.BAD_REQUEST),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS),
    DOMAIN_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_ENTITY),
    MENTOR_NOT_APPROVED(HttpStatus.FORBIDDEN),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus httpStatus;
}
