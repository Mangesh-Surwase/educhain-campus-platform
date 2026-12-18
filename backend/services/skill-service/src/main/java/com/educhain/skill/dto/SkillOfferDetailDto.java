package com.educhain.skill.dto;

import java.util.List;

public record SkillOfferDetailDto(
        SkillOfferDto offer,
        SkillTeacherSummaryDto teacher,
        List<SkillMediaDto> media,
        List<SkillProofDto> proofs,
        List<SkillCommentDto> comments,
        boolean likedByMe,
        boolean bookmarkedByMe,
        String verificationStatus
) {
}
