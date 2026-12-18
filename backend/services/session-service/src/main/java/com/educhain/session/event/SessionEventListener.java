package com.educhain.session.event;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.outbox.ProcessedEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.session.config.RabbitConfig;
import com.educhain.session.repository.ProcessedEventRepository;
import com.educhain.session.service.SessionProvisioningService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

/**
 * Idempotent RabbitMQ consumers provisioning and updating live session rooms from scheduling events.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionEventListener {

    private static final String CONSUMER_NAME = "session-service";

    private final ProcessedEventRepository processedEventRepository;
    private final SessionProvisioningService provisioningService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.SLOT_CONFIRMED_QUEUE)
    @Transactional
    public void onSlotConfirmed(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.ScheduleSlotConfirmedPayload> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            provisioningService.provisionFromConfirmedSlot(envelope.payload());
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), CONSUMER_NAME));
        } catch (Exception ex) {
            log.error("Failed processing schedule.slot_confirmed event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SCHEDULE_RESCHEDULED_QUEUE)
    @Transactional
    public void onScheduleRescheduled(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            Map<String, Object> payload = envelope.payload();
            if (payload != null && payload.get("bookingId") != null) {
                Long bookingId = Long.valueOf(String.valueOf(payload.get("bookingId")));
                Instant newStartAt = payload.get("newStartAt") != null
                        ? Instant.parse(String.valueOf(payload.get("newStartAt")))
                        : null;
                Instant newEndAt = payload.get("newEndAt") != null
                        ? Instant.parse(String.valueOf(payload.get("newEndAt")))
                        : null;
                provisioningService.rescheduleByBookingId(bookingId, newStartAt, newEndAt);
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), CONSUMER_NAME));
        } catch (Exception ex) {
            log.error("Failed processing schedule.rescheduled event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.SCHEDULE_CANCELLED_QUEUE)
    @Transactional
    public void onScheduleCancelled(String rawMessage) {
        try {
            EventEnvelope<Map<String, Object>> envelope =
                    objectMapper.readValue(rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            Map<String, Object> payload = envelope.payload();
            if (payload != null && payload.get("bookingId") != null) {
                Long bookingId = Long.valueOf(String.valueOf(payload.get("bookingId")));
                provisioningService.cancelByBookingId(bookingId);
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), CONSUMER_NAME));
        } catch (Exception ex) {
            log.error("Failed processing schedule.cancelled event", ex);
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
            if (envelope.payload() != null && envelope.payload().userId() != null) {
                provisioningService.cancelScheduledForSuspendedUser(envelope.payload().userId());
            }
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), CONSUMER_NAME));
        } catch (Exception ex) {
            log.error("Failed processing user.suspended event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }
}
