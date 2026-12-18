package com.educhain.skill.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.skill.client.UserSummaryPort;
import com.educhain.skill.dto.VerificationDecisionRequest;
import com.educhain.skill.dto.VerificationRequestDto;
import com.educhain.skill.entity.OfferStatus;
import com.educhain.skill.entity.SkillLevel;
import com.educhain.skill.entity.SkillOffer;
import com.educhain.skill.entity.SkillVerification;
import com.educhain.skill.entity.VerificationStatus;
import com.educhain.skill.repository.OutboxEventRepository;
import com.educhain.skill.repository.SkillOfferRepository;
import com.educhain.skill.repository.SkillVerificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Manages student skill verification requests and mentor review decisions (Section 7.5).
 */
@Service
@RequiredArgsConstructor
public class SkillVerificationService {

    private static final List<VerificationStatus> OPEN_STATUSES =
            List.of(VerificationStatus.REQUESTED, VerificationStatus.IN_REVIEW);

    private final SkillVerificationRepository verificationRepository;
    private final SkillOfferRepository offerRepository;
    private final SkillDiscoveryService discoveryService;
    private final UserSummaryPort userSummaryPort;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;

    /**
     * Submits a mentor verification request for a skill offer owned by the caller.
     */
    @Transactional
    public VerificationRequestDto requestVerification(Long ownerId, Long offerId) {
        Long tenantId = TenantContext.getTenantId();
        SkillOffer offer = offerRepository.findWithDetailsByIdAndTenantId(offerId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Skill offer not found"));
        if (!offer.getOwnerId().equals(ownerId)) {
            throw BusinessException.forbidden("You do not own this skill offer");
        }
        if (offer.getStatus() == OfferStatus.DELETED || offer.getStatus() == OfferStatus.HIDDEN) {
            throw BusinessException.conflict("Cannot verify a deleted or hidden skill offer");
        }
        if (verificationRepository.existsByOfferIdAndStatusIn(offerId, OPEN_STATUSES)) {
            throw BusinessException.conflict("A verification request is already open for this offer");
        }

        SkillVerification req = new SkillVerification();
        req.setOfferId(offerId);
        req.setStatus(VerificationStatus.REQUESTED);
        req.setRequestedAt(Instant.now());
        SkillVerification saved = verificationRepository.save(req);
        return toDto(saved, offer);
    }

    /**
     * Lists pending verification requests for the Mentor Portal queue.
     */
    @Transactional(readOnly = true)
    public List<VerificationRequestDto> listPendingQueue() {
        Long tenantId = TenantContext.getTenantId();
        return verificationRepository.findAllByStatusInOrderByRequestedAtAsc(OPEN_STATUSES).stream()
                .map(v -> offerRepository.findWithDetailsByIdAndTenantId(v.getOfferId(), tenantId)
                        .map(offer -> toDto(v, offer))
                        .orElse(null))
                .filter(dto -> dto != null)
                .toList();
    }

    /**
     * Records a mentor's decision on a verification request and stamps the verified badge on approval.
     */
    @Transactional
    public VerificationRequestDto decideVerification(
            Long mentorId,
            Long verificationId,
            VerificationDecisionRequest decision
    ) {
        if (decision.outcome() != VerificationStatus.VERIFIED
                && decision.outcome() != VerificationStatus.NEEDS_EVIDENCE
                && decision.outcome() != VerificationStatus.REJECTED) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Decision outcome must be VERIFIED, NEEDS_EVIDENCE, or REJECTED"
            );
        }

        Long tenantId = TenantContext.getTenantId();
        SkillVerification verification = verificationRepository.findById(verificationId)
                .orElseThrow(() -> BusinessException.notFound("Verification request not found"));
        if (!OPEN_STATUSES.contains(verification.getStatus())) {
            throw BusinessException.conflict("This verification request has already been decided");
        }

        SkillOffer offer = offerRepository.findWithDetailsByIdAndTenantId(verification.getOfferId(), tenantId)
                .orElseThrow(() -> BusinessException.notFound("Skill offer not found"));
        if (offer.getOwnerId().equals(mentorId)) {
            throw BusinessException.forbidden("Mentors cannot verify their own skill offer");
        }

        Instant now = Instant.now();
        verification.setAssignedMentorId(mentorId);
        verification.setStatus(decision.outcome());
        verification.setRemarks(decision.remarks() == null ? null : decision.remarks().trim());
        verification.setDecidedAt(now);

        if (decision.outcome() == VerificationStatus.VERIFIED) {
            SkillLevel verifiedLevel = decision.level() != null ? decision.level() : offer.getLevel();
            verification.setLevel(verifiedLevel);
            Instant expiresAt = now.plus(365, ChronoUnit.DAYS);
            offer.setVerifiedLevel(verifiedLevel.name());
            offer.setVerifiedBy(mentorId);
            offer.setVerifiedUntil(expiresAt);
            offerRepository.save(offer);

            outboxEventRepository.save(outboxEventFactory.create(
                    "SkillVerification",
                    String.valueOf(verification.getId()),
                    EventTopics.SKILL_VERIFIED,
                    "skill-service",
                    new DomainPayloads.SkillVerifiedPayload(
                            offer.getId(), offer.getOwnerId(), mentorId, verifiedLevel.name(), expiresAt)
            ));
        }

        SkillVerification saved = verificationRepository.save(verification);
        return toDto(saved, offer);
    }

    private VerificationRequestDto toDto(SkillVerification v, SkillOffer offer) {
        String ownerName;
        try {
            ownerName = userSummaryPort.getUserSummary(offer.getOwnerId()).fullName();
        } catch (Exception ex) {
            ownerName = "Campus Peer #" + offer.getOwnerId();
        }
        return new VerificationRequestDto(
                v.getId(),
                offer.getId(),
                offer.getTitle(),
                offer.getSkill().getName(),
                offer.getOwnerId(),
                ownerName,
                v.getRequestedAt(),
                v.getAssignedMentorId(),
                v.getStatus().name(),
                v.getLevel() == null ? null : v.getLevel().name(),
                v.getRemarks(),
                v.getDecidedAt(),
                discoveryService.listOfferProofs(offer.getId())
        );
    }
}
