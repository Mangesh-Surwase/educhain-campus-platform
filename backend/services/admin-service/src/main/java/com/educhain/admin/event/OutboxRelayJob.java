package com.educhain.admin.event;

import com.educhain.admin.config.AdminProperties;
import com.educhain.admin.repository.OutboxEventRepository;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEvent;
import com.educhain.common.events.outbox.OutboxStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelayJob {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final AdminProperties adminProperties;

    @Scheduled(fixedDelay = 3000)
    @Transactional
    public void relayPendingEvents() {
        if (!adminProperties.isOutboxRelayEnabled()) {
            return;
        }
        List<OutboxEvent> pending = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        for (OutboxEvent event : pending) {
            try {
                rabbitTemplate.convertAndSend(EventTopics.EXCHANGE_EVENTS, event.getEventType(), event.getPayloadJson());
                event.setStatus(OutboxStatus.PUBLISHED);
                event.setPublishedAt(Instant.now());
            } catch (Exception ex) {
                log.warn("Failed to publish admin outbox event id={} type={}", event.getEventId(), event.getEventType(), ex);
                event.setRetryCount(event.getRetryCount() + 1);
                if (event.getRetryCount() >= 5) {
                    event.setStatus(OutboxStatus.FAILED);
                }
            }
        }
    }
}
