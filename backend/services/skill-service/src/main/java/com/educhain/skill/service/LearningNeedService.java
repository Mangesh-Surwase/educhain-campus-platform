package com.educhain.skill.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.skill.client.InternalUserSummaryDto;
import com.educhain.skill.client.UserSummaryPort;
import com.educhain.skill.dto.CreateLearningNeedRequest;
import com.educhain.skill.dto.LearningNeedDto;
import com.educhain.skill.entity.BountyStatus;
import com.educhain.skill.entity.LearningNeed;
import com.educhain.skill.entity.NeedStatus;
import com.educhain.skill.entity.Skill;
import com.educhain.skill.entity.SkillStatus;
import com.educhain.skill.repository.LearningNeedRepository;
import com.educhain.skill.repository.OutboxEventRepository;
import com.educhain.skill.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Manages student learning needs ("Looking for...") and urgent skill bounties.
 */
@Service
@RequiredArgsConstructor
public class LearningNeedService {

    private final LearningNeedRepository needRepository;
    private final SkillRepository skillRepository;
    private final UserSummaryPort userSummaryPort;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;

    /**
     * Lists learning needs with optional filters for skill, status, or urgent bounty board.
     */
    @Transactional(readOnly = true)
    public List<LearningNeedDto> listNeeds(
            Long skillId,
            NeedStatus status,
            BountyStatus bountyStatus,
            boolean onlyBounties
    ) {
        Long tenantId = TenantContext.getTenantId();
        return needRepository.searchNeeds(tenantId, skillId, status, bountyStatus, onlyBounties)
                .stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Lists learning needs owned by the authenticated user.
     */
    @Transactional(readOnly = true)
    public List<LearningNeedDto> listMyNeeds(Long ownerId) {
        Long tenantId = TenantContext.getTenantId();
        return needRepository.findAllByTenantIdAndOwnerIdOrderByCreatedAtDesc(tenantId, ownerId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Posts a learning need or urgent skill bounty after verifying onboarding completion.
     */
    @Transactional
    public LearningNeedDto createNeed(Long ownerId, CreateLearningNeedRequest request) {
        Long tenantId = TenantContext.getTenantId();
        InternalUserSummaryDto userSummary = userSummaryPort.getUserSummary(ownerId);
        if (!userSummary.onboardingCompleted()) {
            throw BusinessException.forbidden("Complete campus onboarding before posting a learning need");
        }

        Skill skill = skillRepository.findWithCategoryByIdAndTenantId(request.skillId(), tenantId)
                .orElseThrow(() -> BusinessException.notFound("Selected skill does not exist"));
        if (skill.getStatus() != SkillStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Selected skill is not active");
        }

        Instant expiresAt = request.expiresAt();
        if (expiresAt != null && !expiresAt.isAfter(Instant.now())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Expiry timestamp must be in the future");
        }
        if (request.bountyOpen() && expiresAt == null) {
            // Default urgent bounties to 72 hours when caller leaves expiresAt blank
            expiresAt = Instant.now().plus(72, ChronoUnit.HOURS);
        }

        LearningNeed need = new LearningNeed();
        need.setTenantId(tenantId);
        need.setOwnerId(ownerId);
        need.setSkill(skill);
        need.setTitle(request.title().trim());
        need.setDescription(request.description().trim());
        need.setDesiredLevel(request.desiredLevel());
        need.setUrgency(request.urgency());
        need.setBudgetCredits(request.budgetCredits());
        need.setStatus(NeedStatus.OPEN);
        need.setBountyStatus(request.bountyOpen() ? BountyStatus.OPEN : BountyStatus.NONE);
        need.setExpiresAt(expiresAt);

        LearningNeed saved = needRepository.save(need);
        outboxEventRepository.save(outboxEventFactory.create(
                "LearningNeed",
                String.valueOf(saved.getId()),
                EventTopics.SKILL_NEED_CREATED,
                "skill-service",
                Map.of(
                        "needId", saved.getId(),
                        "ownerId", saved.getOwnerId(),
                        "skillId", saved.getSkill().getId(),
                        "bountyStatus", saved.getBountyStatus().name(),
                        "urgency", saved.getUrgency().name()
                )
        ));
        return toDto(saved);
    }

    /**
     * Updates the status of a learning need owned by the caller.
     */
    @Transactional
    public LearningNeedDto updateNeedStatus(Long ownerId, Long needId, NeedStatus targetStatus) {
        Long tenantId = TenantContext.getTenantId();
        LearningNeed need = needRepository.findWithSkillByIdAndTenantId(needId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Learning need not found"));
        if (!need.getOwnerId().equals(ownerId)) {
            throw BusinessException.forbidden("You do not own this learning need");
        }
        need.setStatus(targetStatus);
        if (need.getBountyStatus() != BountyStatus.NONE) {
            if (targetStatus == NeedStatus.FULFILLED) {
                need.setBountyStatus(BountyStatus.FULFILLED);
            } else if (targetStatus == NeedStatus.CLOSED) {
                need.setBountyStatus(BountyStatus.EXPIRED);
            } else {
                need.setBountyStatus(BountyStatus.OPEN);
            }
        }
        return toDto(needRepository.save(need));
    }

    /**
     * Deletes a learning need owned by the caller.
     */
    @Transactional
    public void deleteNeed(Long ownerId, Long needId) {
        Long tenantId = TenantContext.getTenantId();
        LearningNeed need = needRepository.findWithSkillByIdAndTenantId(needId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Learning need not found"));
        if (!need.getOwnerId().equals(ownerId)) {
            throw BusinessException.forbidden("You do not own this learning need");
        }
        needRepository.delete(need);
    }

    private LearningNeedDto toDto(LearningNeed need) {
        String ownerName = resolveOwnerName(need.getOwnerId());
        return new LearningNeedDto(
                need.getId(),
                need.getOwnerId(),
                ownerName,
                need.getSkill().getId(),
                need.getSkill().getName(),
                need.getSkill().getCategory().getName(),
                need.getTitle(),
                need.getDescription(),
                need.getDesiredLevel().name(),
                need.getUrgency().name(),
                need.getBudgetCredits(),
                need.getStatus().name(),
                need.getBountyStatus().name(),
                need.getExpiresAt(),
                need.getCreatedAt(),
                need.getUpdatedAt()
        );
    }

    private String resolveOwnerName(Long ownerId) {
        try {
            return userSummaryPort.getUserSummary(ownerId).fullName();
        } catch (Exception ex) {
            return "Campus Peer #" + ownerId;
        }
    }
}
