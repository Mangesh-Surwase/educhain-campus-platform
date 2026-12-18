package com.educhain.user.event;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.outbox.ProcessedEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.user.config.RabbitConfig;
import com.educhain.user.repository.ProcessedEventRepository;
import com.educhain.user.service.ProfileService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent RabbitMQ listeners synchronizing verified and suspended identities into {@code educhain_user}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventListener {

    private final ProcessedEventRepository processedEventRepository;
    private final ProfileService profileService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.USER_VERIFIED_QUEUE)
    @Transactional
    public void onUserVerified(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.UserVerifiedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            profileService.provisionFromVerificationEvent(envelope.payload());
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), "user-service"));
        } catch (Exception ex) {
            log.error("Failed processing user.verified event", ex);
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
            profileService.markSuspended(envelope.payload().userId());
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), "user-service"));
        } catch (Exception ex) {
            log.error("Failed processing user.suspended event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }
}
