package com.educhain.common.events;

import com.educhain.common.core.context.CorrelationIdHolder;
import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEvent;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.outbox.OutboxStatus;
import com.educhain.common.events.payload.DomainPayloads;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CommonEventsTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @AfterEach
    void cleanup() {
        CorrelationIdHolder.clear();
    }

    @Test
    void outboxFactorySerializesEnvelopeWithCorrelationId() throws Exception {
        CorrelationIdHolder.set("corr-evt-9");
        OutboxEventFactory factory = new OutboxEventFactory(objectMapper);

        var payload = new DomainPayloads.CreditSettledPayload(10L, 20L, 30L, new BigDecimal("6.00"), new BigDecimal("0.60"));
        OutboxEvent outbox = factory.create("Session", "10", EventTopics.CREDIT_SETTLED, "credit-service", payload);

        assertThat(outbox.getEventId()).isNotBlank();
        assertThat(outbox.getEventType()).isEqualTo(EventTopics.CREDIT_SETTLED);
        assertThat(outbox.getCorrelationId()).isEqualTo("corr-evt-9");
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);

        EventEnvelope<?> roundTrip = objectMapper.readValue(outbox.getPayloadJson(), EventEnvelope.class);
        assertThat(roundTrip.eventType()).isEqualTo(EventTopics.CREDIT_SETTLED);
        assertThat(roundTrip.producer()).isEqualTo("credit-service");
    }
}
