package com.educhain.skill.dto;

import java.util.List;

public record SkillItemDto(
        Long id,
        String name,
        String slug,
        List<String> aliases
) {
}
