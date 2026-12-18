package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.MentorshipStatus;

import java.time.Instant;

public record MentorshipSummaryDto(
        Long id,
        Long mentorId,
        String mentorName,
        Long menteeId,
        String menteeName,
        MentorshipStatus status,
        Instant startedAt,
        Instant endedAt,
        String outcomeSummary
) {
}
