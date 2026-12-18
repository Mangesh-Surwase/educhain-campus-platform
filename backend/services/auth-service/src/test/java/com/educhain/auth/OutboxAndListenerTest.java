package com.educhain.auth;

import com.educhain.auth.entity.Role;
import com.educhain.auth.entity.User;
import com.educhain.auth.entity.UserStatus;
import com.educhain.auth.event.AuthEventListener;
import com.educhain.auth.event.OutboxRelayScheduler;
import com.educhain.auth.repository.OutboxEventRepository;
import com.educhain.auth.repository.ProcessedEventRepository;
import com.educhain.auth.repository.RefreshTokenRepository;
import com.educhain.auth.repository.RoleRepository;
import com.educhain.auth.repository.UserRepository;
import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEvent;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.outbox.OutboxStatus;
import com.educhain.common.events.payload.DomainPayloads;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxAndListenerTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;
    @Mock
    private RabbitTemplate rabbitTemplate;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private OutboxRelayScheduler scheduler;
    private AuthEventListener listener;

    @BeforeEach
    void setUp() {
        scheduler = new OutboxRelayScheduler(outboxEventRepository, rabbitTemplate);
        listener = new AuthEventListener(
                processedEventRepository,
                userRepository,
                roleRepository,
                refreshTokenRepository,
                outboxEventRepository,
                new OutboxEventFactory(objectMapper),
                objectMapper
        );
    }

    @Test
    void outboxRelayPublishesPendingEventsAndMarksPublished() {
        OutboxEvent event = new OutboxEvent();
        event.setEventId("evt-1");
        event.setEventType(EventTopics.USER_VERIFIED);
        event.setPayloadJson("{\"eventId\":\"evt-1\"}");
        event.setStatus(OutboxStatus.PENDING);

        when(outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));

        scheduler.relayPendingEvents();

        verify(rabbitTemplate).convertAndSend(EventTopics.EXCHANGE_EVENTS, EventTopics.USER_VERIFIED, event.getPayloadJson());
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isNotNull();
    }

    @Test
    void userSuspendedEventSuspendsAccountRevokesTokensAndDeduplicates() throws Exception {
        User user = new User();
        user.setId(44L);
        user.setStatus(UserStatus.ACTIVE);
        user.setRoles(new HashSet<>());

        var envelope = EventEnvelope.of(
                EventTopics.ADMIN_USER_SUSPENDED,
                "admin-service",
                new DomainPayloads.UserSuspendedPayload(44L, "Policy violation", Instant.now().plusSeconds(86400))
        );
        String json = objectMapper.writeValueAsString(envelope);

        when(processedEventRepository.existsById(envelope.eventId())).thenReturn(false).thenReturn(true);
        when(userRepository.findById(44L)).thenReturn(Optional.of(user));

        listener.onUserSuspended(json);
        assertThat(user.getStatus()).isEqualTo(UserStatus.SUSPENDED);
        verify(refreshTokenRepository).revokeAllForUser(eq(44L), any());
        verify(outboxEventRepository).save(any());

        // Duplicate delivery ignored
        listener.onUserSuspended(json);
        verify(userRepository).findById(44L);
    }

    @Test
    void mentorApprovedEventAddsMentorRole() throws Exception {
        User user = new User();
        user.setId(55L);
        user.setRoles(new HashSet<>());
        Role mentorRole = new Role();
        mentorRole.setName("MENTOR");

        var envelope = EventEnvelope.of(
                EventTopics.MENTOR_APPLICATION_APPROVED,
                "mentorship-service",
                new DomainPayloads.MentorApplicationApprovedPayload(9L, 55L, List.of("Spring Boot"))
        );
        String json = objectMapper.writeValueAsString(envelope);

        when(processedEventRepository.existsById(envelope.eventId())).thenReturn(false);
        when(roleRepository.findByName("MENTOR")).thenReturn(Optional.of(mentorRole));
        when(userRepository.findById(55L)).thenReturn(Optional.of(user));

        listener.onMentorApproved(json);
        assertThat(user.getRoles()).extracting("name").containsExactly("MENTOR");
        verify(refreshTokenRepository, never()).revokeAllForUser(any(), any());
    }
}
