package com.educhain.mentorship.dto;

import java.math.BigDecimal;

public record MentorImpactDto(
        Long userId,
        int mentorPoints,
        BigDecimal totalHours,
        BigDecimal rating,
        long activeMenteesCount,
        int maxActiveMentees,
        long completedMentorshipsCount,
        int verificationsCompleted,
        int broadcastsHosted
) {
}
