package com.educhain.admin.dto;

import java.time.Instant;
import java.util.List;

public record AdminMentorApplicationDto(
        Long id,
        Long userId,
        String applicantName,
        String type,
        String yearOrDesignation,
        List<String> expertiseAreas,
        String achievements,
        List<String> proofFileIds,
        String motivation,
        String status,
        Long reviewedBy,
        String reviewNote,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
