package com.educhain.common.events.model;

import com.educhain.common.core.context.CorrelationIdHolder;
import com.educhain.common.core.context.TenantContext;

import java.time.Instant;
import java.util.UUID;

/**
 * Standard RabbitMQ event envelope shared by all publishers and consumers (Section 10.13).
 *
 * @param <T> domain event payload record
 */
public record EventEnvelope<T>(
        String eventId,
        String eventType,
        Instant occurredAt,
        Long tenantId,
        String correlationId,
        String producer,
        T payload
) {
    public static <T> EventEnvelope<T> of(String eventType, String producer, T payload) {
        String corr = CorrelationIdHolder.get();
        return new EventEnvelope<>(
                UUID.randomUUID().toString(),
                eventType,
                Instant.now(),
                TenantContext.getTenantId(),
                corr != null ? corr : UUID.randomUUID().toString(),
                producer,
                payload
        );
    }
}
