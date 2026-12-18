package com.educhain.skill.repository;

import com.educhain.skill.entity.BountyStatus;
import com.educhain.skill.entity.LearningNeed;
import com.educhain.skill.entity.NeedStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LearningNeedRepository extends JpaRepository<LearningNeed, Long> {

    @EntityGraph(attributePaths = {"skill", "skill.category"})
    @Query("""
            SELECT n FROM LearningNeed n
            WHERE n.tenantId = :tenantId
              AND (:skillId IS NULL OR n.skill.id = :skillId)
              AND (:status IS NULL OR n.status = :status)
              AND (:bountyStatus IS NULL OR n.bountyStatus = :bountyStatus)
              AND (:onlyBounties = false OR n.bountyStatus <> com.educhain.skill.entity.BountyStatus.NONE)
            ORDER BY n.createdAt DESC
            """)
    List<LearningNeed> searchNeeds(
            @Param("tenantId") Long tenantId,
            @Param("skillId") Long skillId,
            @Param("status") NeedStatus status,
            @Param("bountyStatus") BountyStatus bountyStatus,
            @Param("onlyBounties") boolean onlyBounties
    );

    @EntityGraph(attributePaths = {"skill", "skill.category"})
    List<LearningNeed> findAllByTenantIdAndOwnerIdOrderByCreatedAtDesc(Long tenantId, Long ownerId);

    @EntityGraph(attributePaths = {"skill", "skill.category"})
    Optional<LearningNeed> findWithSkillByIdAndTenantId(Long id, Long tenantId);
}
