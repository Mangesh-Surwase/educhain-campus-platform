package com.educhain.skill.repository;

import com.educhain.skill.entity.SkillTag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SkillTagRepository extends JpaRepository<SkillTag, Long> {
    Optional<SkillTag> findByTenantIdAndSlug(Long tenantId, String slug);
}
