package com.educhain.common.events.outbox;

import com.educhain.common.events.model.EventEnvelope;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;

/**
 * Helper building transactional {@link OutboxEvent} records from typed {@link EventEnvelope}s.
 */
@RequiredArgsConstructor
public class OutboxEventFactory {

    private final ObjectMapper objectMapper;

    /**
     * Serializes an {@link EventEnvelope} into a persistable {@link OutboxEvent}.
     */
    public <T> OutboxEvent create(
            String aggregateType,
            String aggregateId,
            String eventType,
            String producer,
            T payload
    ) {
        EventEnvelope<T> envelope = EventEnvelope.of(eventType, producer, payload);
        try {
            OutboxEvent event = new OutboxEvent();
            event.setEventId(envelope.eventId());
            event.setEventType(envelope.eventType());
            event.setAggregateType(aggregateType);
            event.setAggregateId(aggregateId);
            event.setTenantId(envelope.tenantId());
            event.setCorrelationId(envelope.correlationId());
            event.setPayloadJson(objectMapper.writeValueAsString(envelope));
            event.setStatus(OutboxStatus.PENDING);
            return event;
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize outbox event " + eventType, ex);
        }
    }
}
