package com.educhain.auth.dto;

import com.educhain.auth.entity.PrimaryPortal;
import com.educhain.auth.entity.UserStatus;

/**
 * Response returned on registration and OTP verification.
 */
public record RegistrationResponse(
        Long userId,
        String email,
        UserStatus status,
        PrimaryPortal primaryPortal,
        String message
) {
}
