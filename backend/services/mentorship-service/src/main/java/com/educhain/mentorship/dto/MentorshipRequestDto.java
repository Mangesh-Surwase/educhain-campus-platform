package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.MentorshipRequestStatus;

import java.time.Instant;
import java.time.LocalDate;

public record MentorshipRequestDto(
        Long id,
        Long mentorId,
        String mentorName,
        Long menteeId,
        String menteeName,
        String goalTitle,
        String goalDescription,
        LocalDate targetDate,
        MentorshipRequestStatus status,
        String declineReason,
        Instant createdAt,
        Instant decidedAt
) {
}
