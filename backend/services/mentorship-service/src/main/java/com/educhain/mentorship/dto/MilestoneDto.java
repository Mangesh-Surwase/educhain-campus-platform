package com.educhain.mentorship.dto;

import java.time.Instant;
import java.time.LocalDate;

public record MilestoneDto(
        Long id,
        Long goalId,
        String title,
        LocalDate dueDate,
        Instant completedAt,
        Instant createdAt
) {
}
