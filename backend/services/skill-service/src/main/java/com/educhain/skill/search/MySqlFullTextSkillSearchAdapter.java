package com.educhain.skill.search;

import com.educhain.skill.dto.SkillSearchCriteria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MySQL {@code FULLTEXT} search adapter (Section 10.5 / 11.14) using {@code MATCH(title, description) AGAINST(...)}.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.skill.search-mode", havingValue = "mysql", matchIfMissing = true)
public class MySqlFullTextSkillSearchAdapter implements SkillSearchPort {

    private final EntityManager entityManager;

    @Override
    public Page<Long> searchActiveOfferIds(Long tenantId, SkillSearchCriteria criteria) {
        StringBuilder where = new StringBuilder(" WHERE o.tenant_id = :tenantId AND o.status = 'ACTIVE' ");
        Map<String, Object> params = new HashMap<>();
        params.put("tenantId", tenantId);

        boolean hasQuery = criteria.query() != null && !criteria.query().isBlank();
        if (hasQuery) {
            where.append(" AND (MATCH(o.title, o.description) AGAINST(:q IN NATURAL LANGUAGE MODE) OR LOWER(s.name) LIKE :likeQ) ");
            params.put("q", criteria.query().trim());
            params.put("likeQ", "%" + criteria.query().trim().toLowerCase() + "%");
        }
        if (criteria.categoryId() != null) {
            where.append(" AND s.category_id = :categoryId ");
            params.put("categoryId", criteria.categoryId());
        }
        if (criteria.skillId() != null) {
            where.append(" AND s.id = :skillId ");
            params.put("skillId", criteria.skillId());
        }
        if (criteria.level() != null) {
            where.append(" AND o.level = :level ");
            params.put("level", criteria.level().name());
        }
        if (criteria.mode() != null) {
            where.append(" AND o.mode = :mode ");
            params.put("mode", criteria.mode().name());
        }
        if (criteria.minRating() != null) {
            where.append(" AND o.avg_rating >= :minRating ");
            params.put("minRating", criteria.minRating());
        }
        if (criteria.verifiedOnly()) {
            where.append(" AND o.verified_level IS NOT NULL AND (o.verified_until IS NULL OR o.verified_until > :now) ");
            params.put("now", Instant.now());
        }

        String orderBy = switch (criteria.sort() == null ? "newest" : criteria.sort()) {
            case "rating" -> " ORDER BY o.avg_rating DESC, o.sessions_count DESC, o.id DESC ";
            case "popular" -> " ORDER BY o.sessions_count DESC, o.likes_count DESC, o.id DESC ";
            case "rate_asc" -> " ORDER BY o.credit_rate_per_hour ASC, o.avg_rating DESC, o.id DESC ";
            default -> hasQuery
                    ? " ORDER BY MATCH(o.title, o.description) AGAINST(:q IN NATURAL LANGUAGE MODE) DESC, o.avg_rating DESC, o.id DESC "
                    : " ORDER BY o.created_at DESC, o.id DESC ";
        };

        String baseFrom = " FROM skill_offers o JOIN skills s ON s.id = o.skill_id ";
        Query countQuery = entityManager.createNativeQuery("SELECT COUNT(*) " + baseFrom + where);
        Query idQuery = entityManager.createNativeQuery("SELECT o.id " + baseFrom + where + orderBy);
        params.forEach((k, v) -> {
            countQuery.setParameter(k, v);
            idQuery.setParameter(k, v);
        });

        long total = ((Number) countQuery.getSingleResult()).longValue();
        PageRequest pageReq = PageRequest.of(Math.max(0, criteria.page()), Math.min(Math.max(1, criteria.size()), 50));
        idQuery.setFirstResult((int) pageReq.getOffset());
        idQuery.setMaxResults(pageReq.getPageSize());

        @SuppressWarnings("unchecked")
        List<Number> rawIds = idQuery.getResultList();
        List<Long> ids = rawIds.stream().map(Number::longValue).toList();
        return new PageImpl<>(ids, pageReq, total);
    }
}
