package com.educhain.skill.dto;

public record SuggestedTeacherDto(
        SkillCardDto offer,
        double score,
        int sharedWeeklySlots,
        String reason
) {
}
