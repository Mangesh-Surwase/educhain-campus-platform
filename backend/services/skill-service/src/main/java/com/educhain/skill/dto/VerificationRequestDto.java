package com.educhain.skill.dto;

import java.time.Instant;
import java.util.List;

public record VerificationRequestDto(
        Long id,
        Long offerId,
        String offerTitle,
        String skillName,
        Long ownerId,
        String ownerName,
        Instant requestedAt,
        Long assignedMentorId,
        String status,
        String level,
        String remarks,
        Instant decidedAt,
        List<SkillProofDto> proofs
) {
}
