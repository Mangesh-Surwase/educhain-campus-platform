package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.GoalStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record GoalDto(
        Long id,
        Long mentorshipId,
        String title,
        String description,
        LocalDate targetDate,
        GoalStatus status,
        Instant createdAt,
        List<MilestoneDto> milestones
) {
}
