package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.VerificationTaskOutcome;

import java.time.Instant;

public record VerificationTaskDto(
        Long id,
        Long verificationId,
        Long mentorId,
        String taskDescription,
        Instant dueAt,
        String submissionUrl,
        VerificationTaskOutcome outcome,
        Instant createdAt,
        Instant updatedAt
) {
}
