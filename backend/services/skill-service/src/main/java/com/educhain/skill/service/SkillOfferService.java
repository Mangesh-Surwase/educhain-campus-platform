package com.educhain.skill.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.skill.client.InternalUserSummaryDto;
import com.educhain.skill.client.UserSummaryPort;
import com.educhain.skill.dto.SaveSkillOfferRequest;
import com.educhain.skill.dto.SkillOfferDto;
import com.educhain.skill.dto.SkillOfferInternalDto;
import com.educhain.skill.entity.OfferStatus;
import com.educhain.skill.entity.Skill;
import com.educhain.skill.entity.SkillLevel;
import com.educhain.skill.entity.SkillOffer;
import com.educhain.skill.entity.SkillStatus;
import com.educhain.skill.entity.SkillTag;
import com.educhain.skill.repository.OutboxEventRepository;
import com.educhain.skill.repository.SkillOfferRepository;
import com.educhain.skill.repository.SkillRepository;
import com.educhain.skill.repository.SkillTagRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Manages skill offer creation, updates, pause/resume lifecycle, rate bands, and active caps.
 */
@Service
@RequiredArgsConstructor
public class SkillOfferService {

    private static final int MAX_ACTIVE_OFFERS_PER_USER = 10;
    private static final Set<Integer> ALLOWED_DURATIONS = Set.of(30, 45, 60, 90);

    private final SkillOfferRepository offerRepository;
    private final SkillRepository skillRepository;
    private final SkillTagRepository tagRepository;
    private final UserSummaryPort userSummaryPort;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final ObjectMapper objectMapper;

    /**
     * Lists all non-deleted skill offers owned by the caller.
     */
    @Transactional(readOnly = true)
    public List<SkillOfferDto> listMyOffers(Long ownerId) {
        Long tenantId = TenantContext.getTenantId();
        return offerRepository
                .findAllByTenantIdAndOwnerIdAndStatusNotOrderByCreatedAtDesc(tenantId, ownerId, OfferStatus.DELETED)
                .stream()
                .map(this::toDto)
                .toList();
    }

    /**
     * Creates a new active skill offer after enforcing onboarding completion, active limit, and rate band rules.
     */
    @Transactional
    public SkillOfferDto createOffer(Long ownerId, SaveSkillOfferRequest request) {
        Long tenantId = TenantContext.getTenantId();
        InternalUserSummaryDto userSummary = userSummaryPort.getUserSummary(ownerId);
        if (!userSummary.onboardingCompleted()) {
            throw BusinessException.forbidden("Complete campus onboarding before posting a skill offer");
        }

        if (offerRepository.countByTenantIdAndOwnerIdAndStatus(tenantId, ownerId, OfferStatus.ACTIVE) >= MAX_ACTIVE_OFFERS_PER_USER) {
            throw BusinessException.conflict("Maximum " + MAX_ACTIVE_OFFERS_PER_USER + " active skill offers allowed");
        }

        Skill skill = resolveActiveSkill(tenantId, request.skillId());
        validateRateBand(request.level(), request.creditRatePerHour());
        List<Integer> normalizedDurations = validateAndNormalizeDurations(request.sessionLengthOptions());

        SkillOffer offer = new SkillOffer();
        offer.setTenantId(tenantId);
        offer.setOwnerId(ownerId);
        offer.setSkill(skill);
        offer.setTitle(request.title().trim());
        offer.setDescription(request.description().trim());
        offer.setLevel(request.level());
        offer.setMode(request.mode());
        offer.setCreditRatePerHour(request.creditRatePerHour());
        offer.setSessionLengthOptions(serializeIntList(normalizedDurations));
        offer.setStatus(OfferStatus.ACTIVE);
        offer.setTags(resolveTags(tenantId, request.tags()));

        SkillOffer saved = offerRepository.save(offer);
        publishOfferEvent(EventTopics.SKILL_OFFER_CREATED, saved);
        return toDto(saved);
    }

    /**
     * Updates an existing offer owned by the caller.
     */
    @Transactional
    public SkillOfferDto updateOffer(Long ownerId, Long offerId, SaveSkillOfferRequest request) {
        Long tenantId = TenantContext.getTenantId();
        SkillOffer offer = getOwnedMutableOffer(tenantId, ownerId, offerId);

        Skill skill = resolveActiveSkill(tenantId, request.skillId());
        validateRateBand(request.level(), request.creditRatePerHour());
        List<Integer> normalizedDurations = validateAndNormalizeDurations(request.sessionLengthOptions());

        offer.setSkill(skill);
        offer.setTitle(request.title().trim());
        offer.setDescription(request.description().trim());
        offer.setLevel(request.level());
        offer.setMode(request.mode());
        offer.setCreditRatePerHour(request.creditRatePerHour());
        offer.setSessionLengthOptions(serializeIntList(normalizedDurations));
        offer.setTags(resolveTags(tenantId, request.tags()));

        SkillOffer saved = offerRepository.save(offer);
        publishOfferEvent(EventTopics.SKILL_OFFER_UPDATED, saved);
        return toDto(saved);
    }

    /**
     * Toggles offer status between ACTIVE and PAUSED for the owner.
     */
    @Transactional
    public SkillOfferDto updateOfferStatus(Long ownerId, Long offerId, OfferStatus targetStatus) {
        if (targetStatus != OfferStatus.ACTIVE && targetStatus != OfferStatus.PAUSED) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Status must be ACTIVE or PAUSED");
        }
        Long tenantId = TenantContext.getTenantId();
        SkillOffer offer = getOwnedMutableOffer(tenantId, ownerId, offerId);

        if (targetStatus == OfferStatus.ACTIVE && offer.getStatus() != OfferStatus.ACTIVE) {
            long activeCount = offerRepository.countByTenantIdAndOwnerIdAndStatus(tenantId, ownerId, OfferStatus.ACTIVE);
            if (activeCount >= MAX_ACTIVE_OFFERS_PER_USER) {
                throw BusinessException.conflict("Maximum " + MAX_ACTIVE_OFFERS_PER_USER + " active skill offers allowed");
            }
        }

        offer.setStatus(targetStatus);
        SkillOffer saved = offerRepository.save(offer);
        publishOfferEvent(EventTopics.SKILL_OFFER_UPDATED, saved);
        return toDto(saved);
    }

    /**
     * Soft-deletes an offer owned by the caller.
     */
    @Transactional
    public void deleteOffer(Long ownerId, Long offerId) {
        Long tenantId = TenantContext.getTenantId();
        SkillOffer offer = getOwnedMutableOffer(tenantId, ownerId, offerId);
        offer.setStatus(OfferStatus.DELETED);
        SkillOffer saved = offerRepository.save(offer);
        publishOfferEvent(EventTopics.SKILL_OFFER_UPDATED, saved);
    }

    /**
     * Returns internal offer snapshot for {@code exchange-service}.
     */
    @Transactional(readOnly = true)
    public SkillOfferInternalDto getInternalOffer(Long offerId) {
        Long tenantId = TenantContext.getTenantId();
        SkillOffer offer = offerRepository.findWithDetailsByIdAndTenantId(offerId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Skill offer not found"));
        return new SkillOfferInternalDto(
                offer.getId(),
                offer.getOwnerId(),
                offer.getSkill().getId(),
                offer.getSkill().getName(),
                offer.getTitle(),
                offer.getLevel().name(),
                offer.getMode().name(),
                offer.getCreditRatePerHour(),
                parseIntList(offer.getSessionLengthOptions()),
                offer.getStatus().name(),
                offer.getVerifiedLevel()
        );
    }

    /**
     * Returns verified skill offers held by a user for showcase/transcript enrichment.
     */
    @Transactional(readOnly = true)
    public List<SkillOfferDto> listVerifiedOffersForUser(Long userId) {
        Long tenantId = TenantContext.getTenantId();
        Instant now = Instant.now();
        return offerRepository
                .findAllByTenantIdAndOwnerIdAndStatusIn(tenantId, userId, List.of(OfferStatus.ACTIVE, OfferStatus.PAUSED))
                .stream()
                .filter(o -> o.getVerifiedLevel() != null && (o.getVerifiedUntil() == null || o.getVerifiedUntil().isAfter(now)))
                .map(this::toDto)
                .toList();
    }

    private SkillOffer getOwnedMutableOffer(Long tenantId, Long ownerId, Long offerId) {
        SkillOffer offer = offerRepository.findWithDetailsByIdAndTenantId(offerId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Skill offer not found"));
        if (!offer.getOwnerId().equals(ownerId)) {
            throw BusinessException.forbidden("You do not own this skill offer");
        }
        if (offer.getStatus() == OfferStatus.HIDDEN || offer.getStatus() == OfferStatus.DELETED) {
            throw BusinessException.conflict("This skill offer can no longer be modified");
        }
        return offer;
    }

    private Skill resolveActiveSkill(Long tenantId, Long skillId) {
        Skill skill = skillRepository.findWithCategoryByIdAndTenantId(skillId, tenantId)
                .orElseThrow(() -> BusinessException.notFound("Selected skill does not exist"));
        if (skill.getStatus() == SkillStatus.MERGED && skill.getMergedIntoId() != null) {
            return skillRepository.findWithCategoryByIdAndTenantId(skill.getMergedIntoId(), tenantId)
                    .orElse(skill);
        }
        if (skill.getStatus() != SkillStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Selected skill is not active");
        }
        return skill;
    }

    private void validateRateBand(SkillLevel level, BigDecimal rate) {
        double val = rate.doubleValue();
        if (val < level.getMinCreditsPerHour() || val > level.getMaxCreditsPerHour()) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    String.format(
                            "%s offers must have a credit rate between %.0f and %.0f credits/hour",
                            level.name(), level.getMinCreditsPerHour(), level.getMaxCreditsPerHour()
                    )
            );
        }
    }

    private List<Integer> validateAndNormalizeDurations(List<Integer> raw) {
        List<Integer> normalized = raw.stream().distinct().sorted().toList();
        if (normalized.isEmpty() || !ALLOWED_DURATIONS.containsAll(normalized)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Session length options must be chosen from 30, 45, 60, or 90 minutes"
            );
        }
        return normalized;
    }

    private Set<SkillTag> resolveTags(Long tenantId, List<String> tagNames) {
        Set<SkillTag> resolved = new LinkedHashSet<>();
        if (tagNames == null || tagNames.isEmpty()) {
            return resolved;
        }
        for (String rawName : tagNames) {
            if (rawName == null || rawName.isBlank()) {
                continue;
            }
            String cleanName = rawName.trim();
            String slug = slugify(cleanName);
            if (slug.isBlank()) {
                continue;
            }
            SkillTag tag = tagRepository.findByTenantIdAndSlug(tenantId, slug)
                    .orElseGet(() -> {
                        SkillTag created = new SkillTag();
                        created.setTenantId(tenantId);
                        created.setName(cleanName);
                        created.setSlug(slug);
                        return tagRepository.save(created);
                    });
            resolved.add(tag);
        }
        return resolved;
    }

    private String slugify(String input) {
        return input.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }

    private void publishOfferEvent(String topic, SkillOffer offer) {
        outboxEventRepository.save(outboxEventFactory.create(
                "SkillOffer",
                String.valueOf(offer.getId()),
                topic,
                "skill-service",
                Map.of(
                        "offerId", offer.getId(),
                        "ownerId", offer.getOwnerId(),
                        "skillId", offer.getSkill().getId(),
                        "status", offer.getStatus().name(),
                        "title", offer.getTitle()
                )
        ));
    }

    public SkillOfferDto toDto(SkillOffer offer) {
        List<String> tagNames = offer.getTags().stream()
                .map(SkillTag::getName)
                .sorted()
                .toList();
        return new SkillOfferDto(
                offer.getId(),
                offer.getOwnerId(),
                offer.getSkill().getId(),
                offer.getSkill().getName(),
                offer.getSkill().getCategory().getId(),
                offer.getSkill().getCategory().getName(),
                offer.getTitle(),
                offer.getDescription(),
                offer.getLevel().name(),
                offer.getMode().name(),
                offer.getCreditRatePerHour(),
                parseIntList(offer.getSessionLengthOptions()),
                offer.getStatus().name(),
                offer.getVerifiedLevel(),
                offer.getVerifiedBy(),
                offer.getVerifiedUntil(),
                offer.getAvgRating(),
                offer.getSessionsCount(),
                offer.getLikesCount(),
                offer.getCommentsCount(),
                tagNames,
                offer.getCreatedAt(),
                offer.getUpdatedAt()
        );
    }

    private String serializeIntList(List<Integer> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (Exception ex) {
            return "[30,60]";
        }
    }

    public List<Integer> parseIntList(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of(30, 60);
        }
    }
}
