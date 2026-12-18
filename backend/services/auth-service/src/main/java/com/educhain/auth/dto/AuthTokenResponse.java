package com.educhain.auth.dto;

/**
 * Standard token response returned by login and refresh endpoints (refresh token is set in HttpOnly cookie).
 */
public record AuthTokenResponse(
        String accessToken,
        long expiresIn,
        AuthUserSummary user
) {
}
