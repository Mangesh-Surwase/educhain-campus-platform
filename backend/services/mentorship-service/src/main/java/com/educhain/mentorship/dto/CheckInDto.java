package com.educhain.mentorship.dto;

import java.time.Instant;

public record CheckInDto(
        Long id,
        Long mentorshipId,
        Long authorId,
        int weekNo,
        int mood,
        String progressText,
        String blockers,
        String mentorFeedback,
        Instant createdAt
) {
}
