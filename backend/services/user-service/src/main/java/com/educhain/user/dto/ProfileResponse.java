package com.educhain.user.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Full profile view returned for {@code GET /api/users/me} and onboarding/profile updates.
 */
public record ProfileResponse(
        Long userId,
        String fullName,
        String displayName,
        String prnNumber,
        Long departmentId,
        String departmentName,
        String departmentCode,
        Integer yearOfStudy,
        String division,
        String bio,
        String avatarFileId,
        String linkedinUrl,
        String githubUrl,
        String portfolioUrl,
        List<String> skillsKnownSummary,
        List<String> skillsWantedSummary,
        List<String> languages,
        String timezone,
        boolean onboardingCompleted,
        int profileCompleteness,
        BigDecimal reliabilityScore,
        String transcriptSlug,
        Instant updatedAt
) {
}
