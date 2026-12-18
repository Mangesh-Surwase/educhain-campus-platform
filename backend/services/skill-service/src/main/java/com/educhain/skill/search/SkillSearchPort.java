package com.educhain.skill.search;

import com.educhain.skill.dto.SkillSearchCriteria;
import org.springframework.data.domain.Page;

/**
 * Abstraction for skill offer discovery search (MySQL FULLTEXT in production, JPQL in test, Elastic later).
 */
public interface SkillSearchPort {
    Page<Long> searchActiveOfferIds(Long tenantId, SkillSearchCriteria criteria);
}
