package com.educhain.user.dto;

import java.time.Instant;
import java.time.LocalDate;

public record AchievementDto(
        Long id,
        String title,
        String category,
        String issuer,
        LocalDate achievedDate,
        String description,
        String proofFileId,
        String proofUrl,
        Instant createdAt
) {
}
