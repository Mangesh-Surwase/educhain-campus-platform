package com.educhain.skill.search;

import com.educhain.skill.dto.SkillSearchCriteria;
import com.educhain.skill.entity.OfferStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * JPQL-based search adapter used in H2 test environments where MySQL {@code FULLTEXT} is unavailable.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.skill.search-mode", havingValue = "jpa")
public class JpaSkillSearchAdapter implements SkillSearchPort {

    private final EntityManager entityManager;

    @Override
    public Page<Long> searchActiveOfferIds(Long tenantId, SkillSearchCriteria criteria) {
        StringBuilder where = new StringBuilder(" WHERE o.tenantId = :tenantId AND o.status = :activeStatus ");
        Map<String, Object> params = new HashMap<>();
        params.put("tenantId", tenantId);
        params.put("activeStatus", OfferStatus.ACTIVE);

        if (criteria.query() != null && !criteria.query().isBlank()) {
            where.append(" AND (LOWER(o.title) LIKE :pattern OR LOWER(o.description) LIKE :pattern OR LOWER(s.name) LIKE :pattern) ");
            params.put("pattern", "%" + criteria.query().trim().toLowerCase(Locale.ROOT) + "%");
        }
        if (criteria.categoryId() != null) {
            where.append(" AND s.category.id = :categoryId ");
            params.put("categoryId", criteria.categoryId());
        }
        if (criteria.skillId() != null) {
            where.append(" AND s.id = :skillId ");
            params.put("skillId", criteria.skillId());
        }
        if (criteria.level() != null) {
            where.append(" AND o.level = :level ");
            params.put("level", criteria.level());
        }
        if (criteria.mode() != null) {
            where.append(" AND o.mode = :mode ");
            params.put("mode", criteria.mode());
        }
        if (criteria.minRating() != null) {
            where.append(" AND o.avgRating >= :minRating ");
            params.put("minRating", criteria.minRating());
        }
        if (criteria.verifiedOnly()) {
            where.append(" AND o.verifiedLevel IS NOT NULL AND (o.verifiedUntil IS NULL OR o.verifiedUntil > :now) ");
            params.put("now", Instant.now());
        }

        String orderBy = switch (criteria.sort() == null ? "newest" : criteria.sort()) {
            case "rating" -> " ORDER BY o.avgRating DESC, o.sessionsCount DESC, o.id DESC ";
            case "popular" -> " ORDER BY o.sessionsCount DESC, o.likesCount DESC, o.id DESC ";
            case "rate_asc" -> " ORDER BY o.creditRatePerHour ASC, o.avgRating DESC, o.id DESC ";
            default -> " ORDER BY o.createdAt DESC, o.id DESC ";
        };

        String baseFrom = " FROM SkillOffer o JOIN o.skill s ";
        TypedQuery<Long> countQuery = entityManager.createQuery("SELECT COUNT(o.id) " + baseFrom + where, Long.class);
        TypedQuery<Long> idQuery = entityManager.createQuery("SELECT o.id " + baseFrom + where + orderBy, Long.class);
        params.forEach((k, v) -> {
            countQuery.setParameter(k, v);
            idQuery.setParameter(k, v);
        });

        long total = countQuery.getSingleResult();
        PageRequest pageReq = PageRequest.of(Math.max(0, criteria.page()), Math.min(Math.max(1, criteria.size()), 50));
        idQuery.setFirstResult((int) pageReq.getOffset());
        idQuery.setMaxResults(pageReq.getPageSize());

        List<Long> ids = idQuery.getResultList();
        return new PageImpl<>(ids, pageReq, total);
    }
}
