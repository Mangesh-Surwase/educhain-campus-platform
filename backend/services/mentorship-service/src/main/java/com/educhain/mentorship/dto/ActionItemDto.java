package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.ActionItemStatus;

import java.time.Instant;
import java.time.LocalDate;

public record ActionItemDto(
        Long id,
        Long mentorshipId,
        String title,
        Long assignedTo,
        LocalDate dueDate,
        ActionItemStatus status,
        Instant createdAt
) {
}
