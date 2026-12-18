package com.educhain.exchange.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.exchange.client.InternalUserSummaryDto;
import com.educhain.exchange.client.SkillCatalogPort;
import com.educhain.exchange.client.SkillOfferSnapshotDto;
import com.educhain.exchange.client.UserGatewayPort;
import com.educhain.exchange.config.ExchangeProperties;
import com.educhain.exchange.dto.AcceptExchangeRequest;
import com.educhain.exchange.dto.CounterProposeRequest;
import com.educhain.exchange.dto.CounterProposalDto;
import com.educhain.exchange.dto.CreateExchangeRequest;
import com.educhain.exchange.dto.ExchangeRequestDetailDto;
import com.educhain.exchange.dto.ExchangeRequestDto;
import com.educhain.exchange.dto.ExchangeStatusHistoryDto;
import com.educhain.exchange.dto.ReasonRequest;
import com.educhain.exchange.dto.SlotProposalDto;
import com.educhain.exchange.entity.BookingStatus;
import com.educhain.exchange.entity.CounterProposal;
import com.educhain.exchange.entity.CounterProposalStatus;
import com.educhain.exchange.entity.DeliveryMode;
import com.educhain.exchange.entity.ExchangeRequest;
import com.educhain.exchange.entity.ExchangeStatus;
import com.educhain.exchange.entity.ExchangeStatusHistory;
import com.educhain.exchange.entity.ExchangeType;
import com.educhain.exchange.entity.SlotProposal;
import com.educhain.exchange.entity.SlotProposalStatus;
import com.educhain.exchange.repository.BookingRepository;
import com.educhain.exchange.repository.CounterProposalRepository;
import com.educhain.exchange.repository.ExchangeRequestRepository;
import com.educhain.exchange.repository.ExchangeStatusHistoryRepository;
import com.educhain.exchange.repository.OutboxEventRepository;
import com.educhain.exchange.repository.ReminderJobRepository;
import com.educhain.exchange.repository.SlotProposalRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Orchestrates peer exchange request creation, state transitions, counter-proposals, and expiry.
 */
@Service
@RequiredArgsConstructor
public class ExchangeRequestService {

    private static final Set<Integer> ALLOWED_DURATIONS = Set.of(30, 45, 60, 90);
    private static final Set<ExchangeStatus> ACTIVE_DUPLICATE_STATUSES = EnumSet.of(
            ExchangeStatus.PENDING,
            ExchangeStatus.ACCEPTED,
            ExchangeStatus.SCHEDULED
    );
    private static final long LATE_CANCEL_HOURS = 2L;

    private final ExchangeRequestRepository requestRepository;
    private final ExchangeStatusHistoryRepository historyRepository;
    private final CounterProposalRepository counterProposalRepository;
    private final SlotProposalRepository slotProposalRepository;
    private final BookingRepository bookingRepository;
    private final ReminderJobRepository reminderJobRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final ExchangeStateMachine stateMachine;
    private final CreditEstimator creditEstimator;
    private final UserGatewayPort userGatewayPort;
    private final SkillCatalogPort skillCatalogPort;
    private final ExchangeProperties properties;
    private final ObjectMapper objectMapper;

    /**
     * Validates business guards and creates a new {@code PENDING} exchange request.
     */
    @Transactional
    public ExchangeRequestDto createRequest(Long requesterId, CreateExchangeRequest input) {
        InternalUserSummaryDto requester = userGatewayPort.getUserSummary(requesterId);
        if (!requester.onboardingCompleted()) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Complete your campus onboarding before requesting a skill session"
            );
        }

        SkillOfferSnapshotDto offer = skillCatalogPort.getOfferSnapshot(input.offerId());
        if (!"ACTIVE".equalsIgnoreCase(offer.status())) {
            throw BusinessException.conflict("Selected skill offer is not currently active");
        }
        if (Objects.equals(offer.ownerId(), requesterId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "You cannot request your own skill offer");
        }
        if (userGatewayPort.isBlocked(requesterId, offer.ownerId())) {
            throw new BusinessException(ErrorCode.USER_BLOCKED, "Requests are blocked between these accounts");
        }

        validateDuration(input.estimatedMinutes(), offer.sessionLengthOptions());

        ExchangeType type = input.type() != null ? input.type() : ExchangeType.LEARN;
        validateSwapOfferIfNeeded(type, requesterId, input.swapOfferId());

        Instant now = Instant.now();
        long todayRequests = requestRepository.countByRequesterIdAndCreatedAtAfter(
                requesterId,
                now.minus(24, ChronoUnit.HOURS)
        );
        if (todayRequests >= properties.getDailyRequestCap()) {
            throw new BusinessException(
                    ErrorCode.RATE_LIMITED,
                    "Daily exchange request limit (" + properties.getDailyRequestCap() + ") reached"
            );
        }

        if (requestRepository.existsByRequesterIdAndOfferIdAndStatusIn(
                requesterId, offer.offerId(), ACTIVE_DUPLICATE_STATUSES)) {
            throw BusinessException.conflict("You already have an active request for this skill offer");
        }

        BigDecimal estimatedCredits = creditEstimator.estimateCredits(
                offer.creditRatePerHour(), input.estimatedMinutes(), type);
        creditEstimator.verifyEstimateAllowed(requesterId, estimatedCredits, type);

        ExchangeRequest entity = new ExchangeRequest();
        entity.setTenantId(1L);
        entity.setRequesterId(requesterId);
        entity.setProviderId(offer.ownerId());
        entity.setOfferId(offer.offerId());
        entity.setType(type);
        entity.setMessage(input.message().trim());
        entity.setEstimatedMinutes(input.estimatedMinutes());
        entity.setCreditAmount(estimatedCredits);
        entity.setSwapOfferId(type == ExchangeType.SWAP ? input.swapOfferId() : null);
        entity.setBountyNeedId(input.bountyNeedId());
        entity.setAgenda(trimToNull(input.agenda()));
        entity.setPrepLinksJson(serializePrepLinks(input.prepLinks()));
        entity.setStatus(ExchangeStatus.PENDING);
        entity.setExpiresAt(now.plus(properties.getRequestExpiryHours(), ChronoUnit.HOURS));
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        ExchangeRequest saved = requestRepository.save(entity);
        recordHistory(saved.getId(), null, ExchangeStatus.PENDING, requesterId, "Request created", now);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("requestId", saved.getId());
        payload.put("requesterId", requesterId);
        payload.put("providerId", saved.getProviderId());
        payload.put("offerId", saved.getOfferId());
        payload.put("type", saved.getType().name());
        payload.put("estimatedMinutes", saved.getEstimatedMinutes());
        payload.put("creditAmount", saved.getCreditAmount());
        saveOutbox(saved.getId(), EventTopics.EXCHANGE_REQUESTED, payload);

        return toDto(saved);
    }

    /**
     * Lists exchange requests for the current user filtered by {@code sent} or {@code received} role.
     */
    @Transactional(readOnly = true)
    public Page<ExchangeRequestDto> listRequests(
            Long userId,
            String role,
            ExchangeStatus status,
            Pageable pageable
    ) {
        boolean received = "received".equalsIgnoreCase(role);
        Page<ExchangeRequest> page;
        if (received) {
            page = status == null
                    ? requestRepository.findByProviderIdOrderByCreatedAtDesc(userId, pageable)
                    : requestRepository.findByProviderIdAndStatusOrderByCreatedAtDesc(userId, status, pageable);
        } else {
            page = status == null
                    ? requestRepository.findByRequesterIdOrderByCreatedAtDesc(userId, pageable)
                    : requestRepository.findByRequesterIdAndStatusOrderByCreatedAtDesc(userId, status, pageable);
        }
        return page.map(this::toDto);
    }

    /**
     * Returns detailed exchange request state, transition history, counter-proposals, and slot proposals.
     */
    @Transactional(readOnly = true)
    public ExchangeRequestDetailDto getDetail(Long userId, Long requestId) {
        ExchangeRequest req = loadRequest(requestId);
        requireParticipant(req, userId);

        List<ExchangeStatusHistoryDto> history = historyRepository.findByRequestIdOrderByCreatedAtAsc(requestId)
                .stream()
                .map(h -> new ExchangeStatusHistoryDto(
                        h.getId(), h.getFromStatus(), h.getToStatus(), h.getActorId(), h.getReason(), h.getCreatedAt()))
                .toList();

        List<CounterProposalDto> counters = counterProposalRepository.findByRequestIdOrderByCreatedAtDesc(requestId)
                .stream()
                .map(c -> new CounterProposalDto(
                        c.getId(), c.getProposerId(), c.getProposedMinutes(), c.getProposedCredit(),
                        c.getNote(), c.getStatus(), c.getCreatedAt(), c.getDecidedAt()))
                .toList();

        List<SlotProposalDto> slots = slotProposalRepository.findByRequestIdOrderByStartAtAsc(requestId)
                .stream()
                .map(s -> new SlotProposalDto(
                        s.getId(), s.getRequestId(), s.getProposerId(), s.getStartAt(), s.getEndAt(),
                        s.getMode(), s.getStatus(), s.getCreatedAt()))
                .toList();

        return new ExchangeRequestDetailDto(toDto(req), history, counters, slots);
    }

    /**
     * Accepts a pending exchange request as the skill provider and persists any initial slot proposals.
     */
    @Transactional
    public ExchangeRequestDetailDto accept(Long actorId, Long requestId, AcceptExchangeRequest body) {
        ExchangeRequest req = loadRequest(requestId);
        requireProvider(req, actorId);

        Instant now = Instant.now();
        if (expireIfOverdue(req, now)) {
            throw new BusinessException(ErrorCode.REQUEST_EXPIRED, "Exchange request has expired after 72 hours");
        }

        ExchangeStatus from = req.getStatus();
        stateMachine.assertTransition(from, ExchangeStatus.ACCEPTED, "accept");

        // Finalize any active counter-proposal upon acceptance
        List<CounterProposal> pendingCounters = counterProposalRepository
                .findByRequestIdAndStatus(requestId, CounterProposalStatus.PENDING);
        for (CounterProposal cp : pendingCounters) {
            cp.setStatus(CounterProposalStatus.ACCEPTED);
            cp.setDecidedAt(now);
            counterProposalRepository.save(cp);
            req.setEstimatedMinutes(cp.getProposedMinutes());
            req.setCreditAmount(cp.getProposedCredit());
        }

        creditEstimator.verifyEstimateAllowed(req.getRequesterId(), req.getCreditAmount(), req.getType());

        if (body != null && body.proposedSlots() != null) {
            for (AcceptExchangeRequest.ProposedSlotInput slot : body.proposedSlots()) {
                if (!slot.endAt().isAfter(slot.startAt())) {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Proposed slot endAt must be after startAt");
                }
                if (slot.startAt().isBefore(now.plus(1, ChronoUnit.HOURS))) {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Proposed slots must be at least 1 hour ahead");
                }
                SlotProposal sp = new SlotProposal();
                sp.setRequestId(requestId);
                sp.setProposerId(actorId);
                sp.setStartAt(slot.startAt());
                sp.setEndAt(slot.endAt());
                sp.setMode(slot.mode() != null ? slot.mode() : DeliveryMode.ONLINE);
                sp.setStatus(SlotProposalStatus.PROPOSED);
                sp.setCreatedAt(now);
                slotProposalRepository.save(sp);
            }
        }

        req.setStatus(ExchangeStatus.ACCEPTED);
        req.setAcceptedAt(now);
        req.setUpdatedAt(now);
        requestRepository.save(req);

        String note = body != null ? trimToNull(body.note()) : null;
        recordHistory(requestId, from, ExchangeStatus.ACCEPTED, actorId,
                note != null ? note : "Accepted by provider", now);

        saveOutbox(requestId, EventTopics.EXCHANGE_ACCEPTED, new DomainPayloads.ExchangeAcceptedPayload(
                req.getId(),
                req.getProviderId(),
                req.getRequesterId(),
                req.getOfferId(),
                req.getEstimatedMinutes(),
                req.getCreditAmount()
        ));

        return getDetail(actorId, requestId);
    }

    /**
     * Declines a pending exchange request as the skill provider.
     */
    @Transactional
    public ExchangeRequestDto decline(Long actorId, Long requestId, ReasonRequest body) {
        ExchangeRequest req = loadRequest(requestId);
        requireProvider(req, actorId);

        Instant now = Instant.now();
        ExchangeStatus from = req.getStatus();
        stateMachine.assertTransition(from, ExchangeStatus.DECLINED, "decline");

        req.setStatus(ExchangeStatus.DECLINED);
        req.setUpdatedAt(now);
        requestRepository.save(req);

        String reason = body != null ? trimToNull(body.reason()) : null;
        recordHistory(requestId, from, ExchangeStatus.DECLINED, actorId,
                reason != null ? reason : "Declined by provider", now);

        saveOutbox(requestId, EventTopics.EXCHANGE_DECLINED, Map.of(
                "requestId", req.getId(),
                "requesterId", req.getRequesterId(),
                "providerId", req.getProviderId(),
                "reason", reason != null ? reason : ""
        ));

        return toDto(req);
    }

    /**
     * Submits a counter-proposal adjusting session duration and estimated credits before acceptance.
     */
    @Transactional
    public ExchangeRequestDetailDto counterPropose(Long actorId, Long requestId, CounterProposeRequest body) {
        ExchangeRequest req = loadRequest(requestId);
        requireProvider(req, actorId);

        Instant now = Instant.now();
        if (expireIfOverdue(req, now)) {
            throw new BusinessException(ErrorCode.REQUEST_EXPIRED, "Exchange request has expired");
        }
        if (req.getStatus() != ExchangeStatus.PENDING) {
            throw BusinessException.conflict("Counter-proposals are only allowed while request is PENDING");
        }

        SkillOfferSnapshotDto offer = skillCatalogPort.getOfferSnapshot(req.getOfferId());
        validateDuration(body.proposedMinutes(), offer.sessionLengthOptions());

        List<CounterProposal> existing = counterProposalRepository
                .findByRequestIdAndStatus(requestId, CounterProposalStatus.PENDING);
        for (CounterProposal old : existing) {
            old.setStatus(CounterProposalStatus.SUPERSEDED);
            old.setDecidedAt(now);
            counterProposalRepository.save(old);
        }

        BigDecimal proposedCredit = creditEstimator.estimateCredits(
                offer.creditRatePerHour(), body.proposedMinutes(), req.getType());

        CounterProposal cp = new CounterProposal();
        cp.setRequestId(requestId);
        cp.setProposerId(actorId);
        cp.setProposedMinutes(body.proposedMinutes());
        cp.setProposedCredit(proposedCredit);
        cp.setNote(trimToNull(body.note()));
        cp.setStatus(CounterProposalStatus.PENDING);
        cp.setCreatedAt(now);
        counterProposalRepository.save(cp);

        req.setEstimatedMinutes(body.proposedMinutes());
        req.setCreditAmount(proposedCredit);
        req.setUpdatedAt(now);
        requestRepository.save(req);

        recordHistory(requestId, ExchangeStatus.PENDING, ExchangeStatus.PENDING, actorId,
                "Counter-proposed " + body.proposedMinutes() + " min (" + proposedCredit + " cr)", now);

        return getDetail(actorId, requestId);
    }

    /**
     * Cancels an active exchange request respecting participant permissions and the 2-hour policy.
     */
    @Transactional
    public ExchangeRequestDto cancel(Long actorId, Long requestId, ReasonRequest body) {
        ExchangeRequest req = loadRequest(requestId);
        requireParticipant(req, actorId);

        ExchangeStatus from = req.getStatus();
        if (from == ExchangeStatus.PENDING && !Objects.equals(req.getRequesterId(), actorId)) {
            throw BusinessException.forbidden("Only the requester may cancel a pending request; providers should decline");
        }

        stateMachine.assertTransition(from, ExchangeStatus.CANCELLED, "cancel");
        Instant now = Instant.now();
        boolean lateCancellation = from == ExchangeStatus.SCHEDULED
                && req.getScheduledAt() != null
                && now.isAfter(req.getScheduledAt().minus(LATE_CANCEL_HOURS, ChronoUnit.HOURS));

        req.setStatus(ExchangeStatus.CANCELLED);
        req.setUpdatedAt(now);
        requestRepository.save(req);

        bookingRepository.findByRequestIdAndStatus(requestId, BookingStatus.CONFIRMED)
                .ifPresent(booking -> {
                    booking.setStatus(BookingStatus.CANCELLED);
                    booking.setUpdatedAt(now);
                    bookingRepository.save(booking);
                    reminderJobRepository.deleteByBookingIdAndSentAtIsNull(booking.getId());
                    outboxEventRepository.save(outboxEventFactory.create(
                            "Booking", String.valueOf(booking.getId()),
                            EventTopics.SCHEDULE_CANCELLED, "exchange-service",
                            Map.of(
                                    "bookingId", booking.getId(),
                                    "requestId", req.getId(),
                                    "actorId", actorId,
                                    "lateCancellation", lateCancellation
                            )));
                });

        String reason = body != null ? trimToNull(body.reason()) : null;
        String detail = (lateCancellation ? "[LATE_CANCEL <2h] " : "")
                + (reason != null ? reason : "Cancelled by participant");
        recordHistory(requestId, from, ExchangeStatus.CANCELLED, actorId, detail, now);

        saveOutbox(requestId, EventTopics.EXCHANGE_CANCELLED, Map.of(
                "requestId", req.getId(),
                "actorId", actorId,
                "requesterId", req.getRequesterId(),
                "providerId", req.getProviderId(),
                "previousStatus", from.name(),
                "lateCancellation", lateCancellation
        ));

        return toDto(req);
    }

    /**
     * Expires overdue {@code PENDING} requests whose 72-hour response window has elapsed.
     */
    @Transactional
    public int expireOverduePendingRequests() {
        Instant now = Instant.now();
        List<ExchangeRequest> overdue = requestRepository
                .findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(ExchangeStatus.PENDING, now);
        int count = 0;
        for (ExchangeRequest req : overdue) {
            if (expireIfOverdue(req, now)) {
                count++;
            }
        }
        return count;
    }

    private boolean expireIfOverdue(ExchangeRequest req, Instant now) {
        if (req.getStatus() == ExchangeStatus.PENDING && req.getExpiresAt().isBefore(now)) {
            stateMachine.assertTransition(ExchangeStatus.PENDING, ExchangeStatus.EXPIRED, "expire");
            req.setStatus(ExchangeStatus.EXPIRED);
            req.setUpdatedAt(now);
            requestRepository.save(req);
            recordHistory(req.getId(), ExchangeStatus.PENDING, ExchangeStatus.EXPIRED, null,
                    "Auto-expired after response window elapsed", now);
            saveOutbox(req.getId(), EventTopics.EXCHANGE_EXPIRED, Map.of(
                    "requestId", req.getId(),
                    "requesterId", req.getRequesterId(),
                    "providerId", req.getProviderId()
            ));
            return true;
        }
        return false;
    }

    private void validateDuration(int minutes, List<Integer> offerDurations) {
        if (!ALLOWED_DURATIONS.contains(minutes)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Session duration must be one of 30, 45, 60, or 90 minutes"
            );
        }
        if (offerDurations != null && !offerDurations.isEmpty() && !offerDurations.contains(minutes)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Duration " + minutes + " min is not enabled on this skill offer"
            );
        }
    }

    private void validateSwapOfferIfNeeded(ExchangeType type, Long requesterId, Long swapOfferId) {
        if (type != ExchangeType.SWAP) {
            return;
        }
        if (swapOfferId == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "swapOfferId is required for SWAP requests");
        }
        SkillOfferSnapshotDto swapOffer = skillCatalogPort.getOfferSnapshot(swapOfferId);
        if (!Objects.equals(swapOffer.ownerId(), requesterId)) {
            throw BusinessException.forbidden("Swap offer must belong to the requesting user");
        }
        if (!"ACTIVE".equalsIgnoreCase(swapOffer.status())) {
            throw BusinessException.conflict("Swap skill offer must be active");
        }
    }

    private ExchangeRequest loadRequest(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Exchange request not found"));
    }

    private void requireParticipant(ExchangeRequest req, Long userId) {
        if (!Objects.equals(req.getRequesterId(), userId) && !Objects.equals(req.getProviderId(), userId)) {
            throw BusinessException.forbidden("You do not have access to this exchange request");
        }
    }

    private void requireProvider(ExchangeRequest req, Long userId) {
        if (!Objects.equals(req.getProviderId(), userId)) {
            throw BusinessException.forbidden("Only the skill provider may perform this action");
        }
    }

    private void recordHistory(
            Long requestId,
            ExchangeStatus from,
            ExchangeStatus to,
            Long actorId,
            String reason,
            Instant at
    ) {
        ExchangeStatusHistory entry = new ExchangeStatusHistory();
        entry.setRequestId(requestId);
        entry.setFromStatus(from);
        entry.setToStatus(to);
        entry.setActorId(actorId);
        entry.setReason(reason);
        entry.setCreatedAt(at);
        historyRepository.save(entry);
    }

    private void saveOutbox(Long aggregateId, String eventType, Object payload) {
        outboxEventRepository.save(
                outboxEventFactory.create("ExchangeRequest", String.valueOf(aggregateId),
                        eventType, "exchange-service", payload)
        );
    }

    private ExchangeRequestDto toDto(ExchangeRequest req) {
        String requesterName = resolveUserName(req.getRequesterId());
        String providerName = resolveUserName(req.getProviderId());
        String offerTitle = "Skill Offer #" + req.getOfferId();
        String skillName = null;
        try {
            SkillOfferSnapshotDto snapshot = skillCatalogPort.getOfferSnapshot(req.getOfferId());
            offerTitle = snapshot.title();
            skillName = snapshot.skillName();
        } catch (Exception ignored) {
            // Keep resilient listing if catalog lookup is temporarily unavailable.
        }
        return new ExchangeRequestDto(
                req.getId(),
                req.getRequesterId(),
                requesterName,
                req.getProviderId(),
                providerName,
                req.getOfferId(),
                offerTitle,
                skillName,
                req.getType(),
                req.getMessage(),
                req.getEstimatedMinutes(),
                req.getCreditAmount(),
                req.getSwapOfferId(),
                req.getBountyNeedId(),
                req.getAgenda(),
                deserializePrepLinks(req.getPrepLinksJson()),
                req.getStatus(),
                req.getExpiresAt(),
                req.getAcceptedAt(),
                req.getScheduledAt(),
                req.getCreatedAt(),
                req.getUpdatedAt()
        );
    }

    private String resolveUserName(Long userId) {
        try {
            return userGatewayPort.getUserSummary(userId).fullName();
        } catch (Exception ignored) {
            return "Peer #" + userId;
        }
    }

    private String serializePrepLinks(List<String> links) {
        if (links == null || links.isEmpty()) {
            return null;
        }
        List<String> cleaned = links.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(cleaned);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed serializing prep links", ex);
        }
    }

    private List<String> deserializePrepLinks(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
