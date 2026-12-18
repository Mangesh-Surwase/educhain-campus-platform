package com.educhain.mentorship.event;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEvent;
import com.educhain.common.events.outbox.OutboxStatus;
import com.educhain.mentorship.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Relays pending {@code mentorship-service} outbox events to RabbitMQ {@code educhain.events}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.mentorship.outbox-relay-enabled", havingValue = "true", matchIfMissing = true)
public class MentorshipOutboxRelayScheduler {

    private static final int MAX_RETRIES = 5;

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void relayPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        for (OutboxEvent event : pending) {
            try {
                rabbitTemplate.convertAndSend(EventTopics.EXCHANGE_EVENTS, event.getEventType(), event.getPayloadJson());
                event.setStatus(OutboxStatus.PUBLISHED);
                event.setPublishedAt(Instant.now());
            } catch (Exception ex) {
                int retries = event.getRetryCount() + 1;
                event.setRetryCount(retries);
                if (retries >= MAX_RETRIES) {
                    event.setStatus(OutboxStatus.FAILED);
                }
                log.debug("Deferred mentorship outbox event {} (attempt {}): {}", event.getEventId(), retries, ex.getMessage());
            }
            outboxEventRepository.save(event);
        }
    }
}
