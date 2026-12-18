package com.educhain.communication;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.communication.client.UserDirectoryPort;
import com.educhain.communication.config.CommunicationProperties;
import com.educhain.communication.dto.UpdateNotificationPreferencesRequest;
import com.educhain.communication.event.CommunicationEventListener;
import com.educhain.communication.service.NotificationEmailSender;
import com.educhain.communication.service.NotificationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.thymeleaf.TemplateEngine;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationIntegrationTest {

    @TestConfiguration
    static class TestConfig {
        @Bean
        @Primary
        JwksTokenVerifier testJwksTokenVerifier() {
            return new JwksTokenVerifier(TestJwtFactory.publicKey());
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CommunicationEventListener eventListener;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private TemplateEngine templateEngine;

    @MockitoBean
    private UserDirectoryPort userDirectoryPort;

    @MockitoBean
    private JavaMailSender mailSender;

    private String bearer(long userId, PortalType portal, List<String> roles) {
        return "Bearer " + TestJwtFactory.createToken(userId, "u" + userId + "@college.edu.in", portal, roles);
    }

    @Test
    void handlesRabbitEventsIdempotentlyAndServesFeedUnreadCountOwnershipAndPreferences() throws Exception {
        long ownerId = 7101L;
        long peerId = 7102L;

        when(userDirectoryPort.getUserSummary(peerId)).thenReturn(Optional.of(
                new UserDirectoryPort.UserSummary(peerId, "Ananya Verma", 1L, "COMP", 3, null, true, new BigDecimal("98.0"))
        ));

        // 1. Unauthenticated access rejected cleanly
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());

        // 2. Consume user.verified (idempotent) + skill liked + exchange requested + credit grant + safety alert
        String verifiedJson = objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.USER_VERIFIED,
                "auth-service",
                new DomainPayloads.UserVerifiedPayload(ownerId, "owner7101@college.edu.in", "Riya Sharma", "2026CS7101", 1L, 3, "A", "STUDENT")
        ));
        eventListener.onUserVerified(verifiedJson);
        eventListener.onUserVerified(verifiedJson);

        eventListener.onSkillLiked(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SKILL_OFFER_LIKED,
                "skill-service",
                new DomainPayloads.SkillOfferLikedPayload(55L, ownerId, peerId)
        )));

        eventListener.onExchangeRequested(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.EXCHANGE_REQUESTED,
                "exchange-service",
                Map.of("requestId", 401L, "requesterId", peerId, "providerId", ownerId, "offerId", 55L)
        )));

        eventListener.onCreditGrantApproved(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.CREDIT_FACULTY_GRANT_APPROVED,
                "credit-service",
                new DomainPayloads.FacultyCreditGrantApprovedPayload(12L, ownerId, new BigDecimal("15.00"), 1L, "Mentor honors")
        )));

        eventListener.onScheduleConfirmed(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SCHEDULE_SLOT_CONFIRMED,
                "exchange-service",
                new DomainPayloads.ScheduleSlotConfirmedPayload(901L, 401L, ownerId, peerId, Instant.now().plusSeconds(3600), Instant.now().plusSeconds(7200), "ONLINE")
        )));

        // Verify unread count = 5 (user.verified emitted once despite duplicate delivery)
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(5));

        String listJson = mockMvc.perform(get("/api/notifications?unreadOnly=true&page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5))
                .andExpect(jsonPath("$.meta.totalElements").value(5))
                .andReturn().getResponse().getContentAsString();
        String firstNotifId = objectMapper.readTree(listJson).path("data").get(0).path("id").asText();

        // Non-owner cannot mark someone else's notification read
        mockMvc.perform(post("/api/notifications/" + firstNotifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, bearer(peerId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isForbidden());

        // Owner marks 1 read -> unread drops to 4, then read-all -> 0
        mockMvc.perform(post("/api/notifications/" + firstNotifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readAt").isNotEmpty());

        mockMvc.perform(post("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.markedRead").value(4));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerId, PortalType.STUDENT, List.of("STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(0));

        // 3. Preferences update & validation + in-app suppression bypass for urgent safety reports
        mockMvc.perform(put("/api/notifications/preferences")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerId, PortalType.STUDENT, List.of("STUDENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"emailEnabled\":true,\"inAppEnabled\":true,\"chatDigestEnabled\":false,\"quietHoursStart\":\"99:00\",\"quietHoursEnd\":\"07:00\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/notifications/preferences")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerId, PortalType.STUDENT, List.of("STUDENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateNotificationPreferencesRequest(false, false, true, "22:00", "07:00")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inAppEnabled").value(false));

        // Non-urgent suppressed when inAppEnabled=false
        notificationService.dispatch(ownerId, "SKILL_LIKED", "Suppressed", "Body", "/skills/1", false, null);
        assertThat(notificationService.countUnread(ownerId)).isZero();

        // Urgent safety incident always delivers in-app notification even when preferences disable in-app
        eventListener.onSafetyReported(objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SESSION_SAFETY_REPORTED,
                "session-service",
                new DomainPayloads.SessionSafetyReportedPayload(10L, 500L, ownerId, peerId, "HARASSMENT", "CRITICAL", "Unsafe verbal conduct", true)
        )));
        assertThat(notificationService.countUnread(ownerId)).isEqualTo(1);
    }

    @Test
    void rendersThymeleafAlertTemplatesAndDispatchesViaJavaMailSenderWhenEnabled() {
        CommunicationProperties props = new CommunicationProperties();
        props.setEmailEnabled(true);
        props.setMailFrom("no-reply@educhain.local");
        props.setFrontendBaseUrl("http://localhost:5173");

        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        NotificationEmailSender sender = new NotificationEmailSender(mailSender, templateEngine, props);

        boolean activitySent = sender.sendTemplatedEmail(
                "student@college.edu.in",
                "EduChain – Exchange Request",
                "activity-alert",
                Map.of("recipientName", "Riya", "title", "New Request", "body", "Vikram requested Java help", "actionUrl", "http://localhost:5173/requests")
        );
        boolean urgentSent = sender.sendTemplatedEmail(
                "admin@college.edu.in",
                "[URGENT] Safety Report",
                "urgent-safety-alert",
                Map.of("recipientName", "Faculty Admin", "title", "Critical Safety Incident", "body", "Session #500 flagged", "actionUrl", "http://localhost:5175/credits")
        );

        assertThat(activitySent).isTrue();
        assertThat(urgentSent).isTrue();
        verify(mailSender, atLeastOnce()).send(any(MimeMessage.class));
    }
}
