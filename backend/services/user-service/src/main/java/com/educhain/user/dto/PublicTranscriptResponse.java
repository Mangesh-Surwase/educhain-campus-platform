package com.educhain.user.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Privacy-controlled public resume transcript view returned by {@code GET /api/users/public/transcript/{slug}}.
 */
public record PublicTranscriptResponse(
        String transcriptSlug,
        String fullName,
        String departmentName,
        String departmentCode,
        Integer yearOfStudy,
        String division,
        String bio,
        String githubUrl,
        String linkedinUrl,
        String portfolioUrl,
        List<String> skillsKnownSummary,
        BigDecimal reliabilityScore,
        List<AchievementDto> achievements,
        Instant generatedAt
) {
}
