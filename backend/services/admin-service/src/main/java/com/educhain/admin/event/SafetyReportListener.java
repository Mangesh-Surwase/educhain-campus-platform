package com.educhain.admin.event;

import com.educhain.admin.config.RabbitConfig;
import com.educhain.admin.repository.ProcessedEventRepository;
import com.educhain.admin.service.ModerationService;
import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.outbox.ProcessedEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class SafetyReportListener {

    private final ProcessedEventRepository processedEventRepository;
    private final ModerationService moderationService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.ADMIN_SAFETY_REPORTED_QUEUE)
    @Transactional
    public void onSessionSafetyReported(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.SessionSafetyReportedPayload> envelope = objectMapper.readValue(
                    rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            DomainPayloads.SessionSafetyReportedPayload payload = envelope.payload();
            String snapshotJson = objectMapper.writeValueAsString(payload);
            moderationService.createUrgentSafetyTicket(payload, snapshotJson);
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), "admin-service"));
        } catch (Exception ex) {
            log.error("Failed processing session.safety_reported event", ex);
            throw new IllegalStateException("Failed processing session.safety_reported event", ex);
        }
    }
}
