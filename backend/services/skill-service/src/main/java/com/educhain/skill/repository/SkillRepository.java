package com.educhain.skill.repository;

import com.educhain.skill.entity.Skill;
import com.educhain.skill.entity.SkillStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    @EntityGraph(attributePaths = "category")
    List<Skill> findAllByTenantIdAndStatusOrderByNameAsc(Long tenantId, SkillStatus status);

    @EntityGraph(attributePaths = "category")
    Optional<Skill> findWithCategoryByIdAndTenantId(Long id, Long tenantId);
}
