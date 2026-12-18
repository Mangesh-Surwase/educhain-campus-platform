package com.educhain.user.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Privacy-filtered profile returned for {@code GET /api/users/{id}}.
 */
public record PublicProfileResponse(
        Long userId,
        String fullName,
        String displayName,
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
        BigDecimal reliabilityScore,
        String transcriptSlug
) {
}
