package com.educhain.communication.event;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEvent;
import com.educhain.common.events.outbox.OutboxStatus;
import com.educhain.communication.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Relays pending {@code communication-service} outbox events (e.g., offline chat alerts) to RabbitMQ.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.communication.outbox-relay-enabled", havingValue = "true", matchIfMissing = true)
public class CommunicationOutboxRelayScheduler {

    private static final int MAX_RETRIES = 5;

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelay = 3000)
    @SchedulerLock(name = "communicationOutboxRelay", lockAtMostFor = "PT2M", lockAtLeastFor = "PT1S")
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
                log.debug("Deferred communication outbox event {} (attempt {}): {}", event.getEventId(), retries, ex.getMessage());
            }
            outboxEventRepository.save(event);
        }
    }
}
