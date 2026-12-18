package com.educhain.skill.dto;

import java.math.BigDecimal;

public record SkillTeacherSummaryDto(
        Long userId,
        String fullName,
        String departmentCode,
        Integer yearOfStudy,
        String avatarUrl,
        BigDecimal reliabilityScore
) {
}
