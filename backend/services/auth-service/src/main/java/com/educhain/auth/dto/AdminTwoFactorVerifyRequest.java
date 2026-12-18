package com.educhain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Step 2 payload for completing Admin 2FA login.
 */
public record AdminTwoFactorVerifyRequest(
        @NotBlank(message = "Challenge ID is required")
        String challengeId,

        @NotBlank(message = "2FA code is required")
        @Pattern(regexp = "^(\\d{6}|[A-Za-z0-9]{8,12})$", message = "Invalid 2FA or recovery code format")
        String code
) {
}
