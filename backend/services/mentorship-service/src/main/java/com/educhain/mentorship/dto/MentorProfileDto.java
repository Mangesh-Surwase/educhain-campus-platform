package com.educhain.mentorship.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record MentorProfileDto(
        Long userId,
        String fullName,
        String departmentCode,
        Integer yearOfStudy,
        String avatarUrl,
        String headline,
        List<String> expertiseAreas,
        String mentoringStyle,
        List<String> languages,
        int maxActiveMentees,
        long activeMenteesCount,
        boolean acceptingMentees,
        int mentorPoints,
        BigDecimal totalHours,
        BigDecimal rating,
        int verificationsCompleted,
        int broadcastsHosted,
        Instant updatedAt
) {
}
