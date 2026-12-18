package com.educhain.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Response from step 1 of Admin login requiring TOTP 2FA verification.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminLoginChallengeResponse(
        boolean twoFactorRequired,
        String challengeId,
        boolean setupRequired,
        String otpauthUri,
        String secret
) {
}
