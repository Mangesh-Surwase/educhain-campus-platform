package com.educhain.auth.event;

import com.educhain.auth.config.RabbitConfig;
import com.educhain.auth.entity.Role;
import com.educhain.auth.entity.User;
import com.educhain.auth.entity.UserStatus;
import com.educhain.auth.repository.OutboxEventRepository;
import com.educhain.auth.repository.ProcessedEventRepository;
import com.educhain.auth.repository.RefreshTokenRepository;
import com.educhain.auth.repository.RoleRepository;
import com.educhain.auth.repository.UserRepository;
import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.outbox.ProcessedEvent;
import com.educhain.common.events.payload.DomainPayloads;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Idempotent RabbitMQ consumers reacting to admin suspensions and mentor application approvals.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthEventListener {

    private final ProcessedEventRepository processedEventRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.USER_SUSPENDED_QUEUE)
    @Transactional
    public void onUserSuspended(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.UserSuspendedPayload> envelope = objectMapper.readValue(
                    rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            DomainPayloads.UserSuspendedPayload payload = envelope.payload();
            userRepository.findById(payload.userId()).ifPresent(user -> {
                user.setStatus(UserStatus.SUSPENDED);
                userRepository.save(user);
                refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
                outboxEventRepository.save(outboxEventFactory.create(
                        "User", String.valueOf(user.getId()), EventTopics.USER_SUSPENDED, "auth-service", payload));
            });
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), "auth-service"));
        } catch (Exception ex) {
            log.error("Failed processing user suspension event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }

    @RabbitListener(queues = RabbitConfig.MENTOR_APPROVED_QUEUE)
    @Transactional
    public void onMentorApproved(String rawMessage) {
        try {
            EventEnvelope<DomainPayloads.MentorApplicationApprovedPayload> envelope = objectMapper.readValue(
                    rawMessage, new TypeReference<>() {});
            if (processedEventRepository.existsById(envelope.eventId())) {
                return;
            }
            Long userId = envelope.payload().userId();
            Role mentorRole = roleRepository.findByName("MENTOR")
                    .orElseThrow(() -> new IllegalStateException("MENTOR role missing"));
            userRepository.findById(userId).ifPresent(user -> {
                user.getRoles().add(mentorRole);
                userRepository.save(user);
            });
            processedEventRepository.save(ProcessedEvent.of(envelope.eventId(), "auth-service"));
        } catch (Exception ex) {
            log.error("Failed processing mentor approved event", ex);
            throw new IllegalStateException("Event processing failed", ex);
        }
    }
}
