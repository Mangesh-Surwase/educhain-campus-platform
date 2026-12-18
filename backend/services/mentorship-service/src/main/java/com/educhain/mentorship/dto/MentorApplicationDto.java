package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.ApplicationStatus;
import com.educhain.mentorship.domain.MentorType;

import java.time.Instant;
import java.util.List;

public record MentorApplicationDto(
        Long id,
        Long userId,
        String applicantName,
        MentorType type,
        String yearOrDesignation,
        List<String> expertiseAreas,
        String achievements,
        List<String> proofFileIds,
        String motivation,
        ApplicationStatus status,
        Long reviewedBy,
        String reviewNote,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
