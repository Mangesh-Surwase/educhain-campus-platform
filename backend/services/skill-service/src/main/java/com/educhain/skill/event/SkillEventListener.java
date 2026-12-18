package com.educhain.skill.event;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.outbox.ProcessedEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.skill.config.RabbitConfig;
import com.educhain.skill.entity.OfferStatus;
import com.educhain.skill.entity.SkillOffer;
import com.educhain.skill.repository.ProcessedEventRepository;
import com.educhain.skill.repository.SkillOfferRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Idempotent RabbitMQ consumers updating offer ratings, session counts, and suspension visibility.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SkillEventListener {

    private final ProcessedEventRepository processedEventRepository;
    private final SkillOfferRepository offerRepository;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.REPUTATION_UPDATED_QUEUE)
    @Transactional
    public void onReputationUpdated(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.ReputationUpdatedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            DomainPayloads.ReputationUpdatedPayload payload = envelope.payload();
            if (payload != null && payload.userId() != null && payload.bayesianScore() != null) {
                List<SkillOffer> offers = offerRepository.findAllByOwnerId(payload.userId());
                for (SkillOffer offer : offers) {
                    offer.setAvgRating(payload.bayesianScore());
                }
                offerRepository.saveAll(offers);
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), "skill-service"));
        } catch (Exception ex) {
            log.error("Failed processing reputation.updated event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SESSION_COMPLETED_QUEUE)
    @Transactional
    public void onSessionCompleted(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SessionCompletedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            DomainPayloads.SessionCompletedPayload payload = envelope.payload();
            if (payload != null && payload.teacherId() != null) {
                List<SkillOffer> activeOffers = offerRepository.findAllByOwnerIdAndStatus(
                        payload.teacherId(), OfferStatus.ACTIVE);
                for (SkillOffer offer : activeOffers) {
                    offer.setSessionsCount(offer.getSessionsCount() + 1);
                }
                offerRepository.saveAll(activeOffers);
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), "skill-service"));
        } catch (Exception ex) {
            log.error("Failed processing session.completed event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.USER_SUSPENDED_QUEUE)
    @Transactional
    public void onUserSuspended(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.UserSuspendedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            DomainPayloads.UserSuspendedPayload payload = envelope.payload();
            if (payload != null && payload.userId() != null) {
                List<SkillOffer> offers = offerRepository.findAllByOwnerIdAndStatus(
                        payload.userId(), OfferStatus.ACTIVE);
                for (SkillOffer offer : offers) {
                    offer.setStatus(OfferStatus.HIDDEN);
                }
                offerRepository.saveAll(offers);
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), "skill-service"));
        } catch (Exception ex) {
            log.error("Failed processing user.suspended event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }
}
