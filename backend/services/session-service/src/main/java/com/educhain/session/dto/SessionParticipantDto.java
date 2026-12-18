package com.educhain.session.dto;

import com.educhain.session.entity.ParticipantRole;

import java.time.Instant;

public record SessionParticipantDto(
        Long userId,
        String fullName,
        ParticipantRole role,
        Instant firstJoinAt,
        Instant lastLeaveAt,
        int totalSeconds,
        Instant confirmedAt
) {
}
