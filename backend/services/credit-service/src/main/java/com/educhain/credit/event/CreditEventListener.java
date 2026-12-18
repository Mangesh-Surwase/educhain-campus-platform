package com.educhain.credit.event;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.outbox.ProcessedEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.credit.client.SessionGatewayPort;
import com.educhain.credit.client.SkillCatalogPort;
import com.educhain.credit.config.RabbitConfig;
import com.educhain.credit.dto.EscrowOperationResponse;
import com.educhain.credit.dto.InternalHoldRequest;
import com.educhain.credit.dto.InternalRefundRequest;
import com.educhain.credit.dto.InternalReleaseRequest;
import com.educhain.credit.dto.InternalSettleRequest;
import com.educhain.credit.entity.Escrow;
import com.educhain.credit.entity.Wallet;
import com.educhain.credit.repository.EscrowRepository;
import com.educhain.credit.repository.ProcessedEventRepository;
import com.educhain.credit.repository.WalletRepository;
import com.educhain.credit.service.CreditLedgerService;
import com.educhain.credit.service.LeaderboardService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Idempotent RabbitMQ consumers processing identity verification, exchange escrow,
 * session completion/no-show, and review quality-bonus events.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CreditEventListener {

    private static final String CONSUMER_NAME = "credit-service";

    private final ProcessedEventRepository processedEventRepository;
    private final CreditLedgerService ledgerService;
    private final LeaderboardService leaderboardService;
    private final SkillCatalogPort skillCatalogPort;
    private final SessionGatewayPort sessionGatewayPort;
    private final EscrowRepository escrowRepository;
    private final WalletRepository walletRepository;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.USER_VERIFIED_QUEUE)
    @Transactional
    public void onUserVerified(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.UserVerifiedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(envelope.eventId())) {
                return;
            }
            ledgerService.grantWelcomeBonus(envelope.payload().userId());
            markProcessed(envelope.eventId());
        } catch (Exception ex) {
            log.error("Failed processing user.verified event", ex);
            throw new IllegalStateException("user.verified processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.EXCHANGE_ACCEPTED_QUEUE)
    @Transactional
    public void onExchangeAccepted(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.ExchangeAcceptedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(envelope.eventId())) {
                return;
            }
            DomainPayloads.ExchangeAcceptedPayload payload = envelope.payload();
            SkillCatalogPort.OfferSnapshot offer = skillCatalogPort.getOffer(payload.skillOfferId()).orElse(null);

            ledgerService.holdEscrow(new InternalHoldRequest(
                    payload.requestId(),
                    null,
                    payload.learnerId(),
                    payload.teacherId(),
                    payload.skillOfferId(),
                    payload.estimatedMinutes() > 0 ? payload.estimatedMinutes() : 60,
                    offer != null ? offer.creditRatePerHour() : null,
                    offer != null && offer.isVerified(),
                    payload.creditAmount()
            ));
            markProcessed(envelope.eventId());
        } catch (Exception ex) {
            log.error("Failed processing exchange.accepted event", ex);
            throw new IllegalStateException("exchange.accepted processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.EXCHANGE_CANCELLED_QUEUE)
    @Transactional
    public void onExchangeCancelled(String rawMessage) {
        handleCancellation(rawMessage, "exchange.cancelled");
    }

    @RabbitListener(queues = RabbitConfig.SCHEDULE_CANCELLED_QUEUE)
    @Transactional
    public void onScheduleCancelled(String rawMessage) {
        handleCancellation(rawMessage, "schedule.cancelled");
    }

    @RabbitListener(queues = RabbitConfig.SESSION_COMPLETED_QUEUE)
    @Transactional
    public void onSessionCompleted(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SessionCompletedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(envelope.eventId())) {
                return;
            }
            DomainPayloads.SessionCompletedPayload payload = envelope.payload();
            SessionGatewayPort.SessionSnapshot session = sessionGatewayPort.getSession(payload.sessionId()).orElse(null);
            int effectiveMinutes = session != null && session.effectiveMinutes() > 0
                    ? session.effectiveMinutes()
                    : payload.durationMinutes();
            Integer latestRating = resolveTeacherRating(payload.teacherId());

            EscrowOperationResponse result = ledgerService.settleSession(new InternalSettleRequest(
                    payload.requestId() != null ? payload.requestId() : (session != null ? session.requestId() : null),
                    payload.sessionId(),
                    effectiveMinutes,
                    latestRating,
                    null,
                    null
            ));
            if (result.settledAmount() != null && result.settledAmount().compareTo(BigDecimal.ZERO) > 0) {
                leaderboardService.recordEarnedScore(payload.teacherId(), result.settledAmount());
            }
            markProcessed(envelope.eventId());
        } catch (Exception ex) {
            log.error("Failed processing session.completed event", ex);
            throw new IllegalStateException("session.completed processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SESSION_NO_SHOW_QUEUE)
    @Transactional
    public void onSessionNoShow(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SessionNoShowPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(envelope.eventId())) {
                return;
            }
            DomainPayloads.SessionNoShowPayload payload = envelope.payload();
            Escrow escrow = escrowRepository.findBySessionId(payload.sessionId()).orElse(null);
            boolean absentIsTeacher = escrow != null && isPayee(escrow, payload.absentUserId());

            ledgerService.refundNoShow(new InternalRefundRequest(
                    payload.sessionId(),
                    escrow != null ? escrow.getRequestId() : null,
                    payload.absentUserId(),
                    payload.presentUserId(),
                    absentIsTeacher
            ));
            markProcessed(envelope.eventId());
        } catch (Exception ex) {
            log.error("Failed processing session.no_show event", ex);
            throw new IllegalStateException("session.no_show processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.REVIEW_SUBMITTED_QUEUE)
    @Transactional
    public void onReviewSubmitted(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.ReviewSubmittedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(envelope.eventId())) {
                return;
            }
            DomainPayloads.ReviewSubmittedPayload payload = envelope.payload();
            BigDecimal bonus = ledgerService.applyReviewQualityAdjustment(
                    payload.sessionId(),
                    payload.revieweeId(),
                    payload.rating()
            );
            if (bonus.compareTo(BigDecimal.ZERO) > 0) {
                leaderboardService.recordEarnedScore(payload.revieweeId(), bonus);
            }
            markProcessed(envelope.eventId());
        } catch (Exception ex) {
            log.error("Failed processing review.submitted event", ex);
            throw new IllegalStateException("review.submitted processing failed", ex);
        }
    }

    private void handleCancellation(String rawMessage, String eventLabel) {
        try {
            EventEnvelope<Map<String, Object>> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (alreadyProcessed(envelope.eventId())) {
                return;
            }
            Map<String, Object> payload = envelope.payload();
            Long requestId = asLong(payload.get("requestId"));
            Long actorId = asLong(payload.get("actorId"));
            boolean lateCancellation = Boolean.TRUE.equals(payload.get("lateCancellation"));

            if (requestId != null) {
                Escrow escrow = escrowRepository.findByRequestId(requestId).orElse(null);
                if (escrow != null) {
                    boolean teacherCancelled = isPayee(escrow, actorId);
                    ledgerService.releaseEscrow(new InternalReleaseRequest(
                            requestId,
                            lateCancellation,
                            actorId,
                            teacherCancelled
                    ));
                }
            }
            markProcessed(envelope.eventId());
        } catch (Exception ex) {
            log.error("Failed processing {} event", eventLabel, ex);
            throw new IllegalStateException(eventLabel + " processing failed", ex);
        }
    }

    private boolean alreadyProcessed(String eventId) {
        return eventId != null && processedEventRepository.existsById(eventId);
    }

    private void markProcessed(String eventId) {
        if (eventId != null) {
            processedEventRepository.save(ProcessedEvent.of(eventId, CONSUMER_NAME));
        }
    }

    private boolean isPayee(Escrow escrow, Long userId) {
        if (userId == null) {
            return false;
        }
        return walletRepository.findById(escrow.getPayeeWalletId())
                .map(Wallet::getUserId)
                .map(userId::equals)
                .orElse(false);
    }

    private Integer resolveTeacherRating(Long teacherId) {
        SessionGatewayPort.ReputationSnapshot rep = sessionGatewayPort.getReputation(teacherId).orElse(null);
        if (rep == null || rep.ratingCount() <= 0 || rep.bayesianScore() == null) {
            return null;
        }
        double score = rep.bayesianScore().doubleValue();
        if (score >= 4.5) {
            return 5;
        }
        if (score >= 4.0) {
            return 4;
        }
        if (score < 3.0) {
            return 2;
        }
        return 3;
    }

    private Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String str && !str.isBlank()) {
            return Long.parseLong(str.trim());
        }
        return null;
    }
}
