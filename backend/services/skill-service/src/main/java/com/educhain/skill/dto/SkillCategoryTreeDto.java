package com.educhain.skill.dto;

import java.util.List;

public record SkillCategoryTreeDto(
        Long id,
        String name,
        String slug,
        String icon,
        int sortOrder,
        List<SkillItemDto> skills
) {
}
