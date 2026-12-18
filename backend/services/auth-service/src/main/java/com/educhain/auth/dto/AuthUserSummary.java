package com.educhain.auth.dto;

import java.util.Set;

/**
 * Authenticated user summary returned alongside access tokens.
 */
public record AuthUserSummary(
        Long id,
        String fullName,
        String email,
        String prnNumber,
        Long departmentId,
        Integer yearOfStudy,
        String division,
        String primaryPortal,
        Set<String> roles,
        boolean twoFactorEnabled
) {
}
