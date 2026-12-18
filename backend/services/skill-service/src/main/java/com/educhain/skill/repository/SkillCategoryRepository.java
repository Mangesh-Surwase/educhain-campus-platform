package com.educhain.skill.repository;

import com.educhain.skill.entity.SkillCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SkillCategoryRepository extends JpaRepository<SkillCategory, Long> {
    List<SkillCategory> findAllByTenantIdOrderBySortOrderAscIdAsc(Long tenantId);
}
