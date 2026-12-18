package com.educhain.skill.repository;

import com.educhain.skill.entity.OfferStatus;
import com.educhain.skill.entity.SkillOffer;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SkillOfferRepository extends JpaRepository<SkillOffer, Long> {

    long countByTenantIdAndOwnerIdAndStatus(Long tenantId, Long ownerId, OfferStatus status);

    @EntityGraph(attributePaths = {"skill", "skill.category", "tags"})
    List<SkillOffer> findAllByTenantIdAndOwnerIdAndStatusNotOrderByCreatedAtDesc(
            Long tenantId, Long ownerId, OfferStatus excludedStatus);

    @EntityGraph(attributePaths = {"skill", "skill.category", "tags"})
    Optional<SkillOffer> findWithDetailsByIdAndTenantId(Long id, Long tenantId);

    @EntityGraph(attributePaths = {"skill", "skill.category"})
    List<SkillOffer> findAllByTenantIdAndOwnerIdAndStatusIn(
            Long tenantId, Long ownerId, Collection<OfferStatus> statuses);

    @EntityGraph(attributePaths = {"skill", "skill.category", "tags"})
    List<SkillOffer> findAllByTenantIdAndStatusAndSkillIdOrderByAvgRatingDescSessionsCountDesc(
            Long tenantId, OfferStatus status, Long skillId);

    @EntityGraph(attributePaths = {"skill", "skill.category", "tags"})
    List<SkillOffer> findAllByTenantIdAndStatusOrderBySessionsCountDescLikesCountDescAvgRatingDesc(
            Long tenantId, OfferStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"skill", "skill.category", "tags"})
    @Query("SELECT o FROM SkillOffer o WHERE o.tenantId = :tenantId AND o.id IN :ids AND o.status = com.educhain.skill.entity.OfferStatus.ACTIVE")
    List<SkillOffer> findActiveByIds(@Param("tenantId") Long tenantId, @Param("ids") Collection<Long> ids);

    List<SkillOffer> findAllByOwnerId(Long ownerId);

    List<SkillOffer> findAllByOwnerIdAndStatus(Long ownerId, OfferStatus status);
}
