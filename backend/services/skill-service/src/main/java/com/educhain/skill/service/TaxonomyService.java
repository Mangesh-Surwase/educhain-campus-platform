package com.educhain.skill.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.skill.dto.SkillCategoryTreeDto;
import com.educhain.skill.dto.SkillItemDto;
import com.educhain.skill.entity.Skill;
import com.educhain.skill.entity.SkillCategory;
import com.educhain.skill.entity.SkillStatus;
import com.educhain.skill.repository.SkillCategoryRepository;
import com.educhain.skill.repository.SkillRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Serves controlled skill categories and canonical skills for the active college tenant.
 */
@Service
@RequiredArgsConstructor
public class TaxonomyService {

    private final SkillCategoryRepository categoryRepository;
    private final SkillRepository skillRepository;
    private final ObjectMapper objectMapper;

    /**
     * Returns ordered skill categories each populated with its active skills.
     */
    @Transactional(readOnly = true)
    public List<SkillCategoryTreeDto> getCategoryTree() {
        Long tenantId = TenantContext.getTenantId();
        List<SkillCategory> categories = categoryRepository.findAllByTenantIdOrderBySortOrderAscIdAsc(tenantId);
        List<Skill> activeSkills = skillRepository.findAllByTenantIdAndStatusOrderByNameAsc(tenantId, SkillStatus.ACTIVE);

        Map<Long, List<SkillItemDto>> byCategory = activeSkills.stream()
                .collect(Collectors.groupingBy(
                        s -> s.getCategory().getId(),
                        Collectors.mapping(this::toSkillItem, Collectors.toList())
                ));

        return categories.stream()
                .map(cat -> new SkillCategoryTreeDto(
                        cat.getId(),
                        cat.getName(),
                        cat.getSlug(),
                        cat.getIcon(),
                        cat.getSortOrder(),
                        byCategory.getOrDefault(cat.getId(), List.of())
                ))
                .toList();
    }

    private SkillItemDto toSkillItem(Skill skill) {
        List<String> aliases = parseAliases(skill.getAliases());
        return new SkillItemDto(skill.getId(), skill.getName(), skill.getSlug(), aliases);
    }

    private List<String> parseAliases(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }
}
