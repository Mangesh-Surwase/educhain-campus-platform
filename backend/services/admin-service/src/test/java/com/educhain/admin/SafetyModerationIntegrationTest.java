package com.educhain.admin;

import com.educhain.admin.domain.ModerationActionType;
import com.educhain.admin.domain.ReportPriority;
import com.educhain.admin.dto.ModerationActionRequest;
import com.educhain.admin.event.SafetyReportListener;
import com.educhain.admin.repository.AuditLogRepository;
import com.educhain.admin.repository.OutboxEventRepository;
import com.educhain.admin.repository.ReportRepository;
import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SafetyModerationIntegrationTest {

    @TestConfiguration
    static class TestJwtConfig {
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
    private SafetyReportListener safetyReportListener;

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Test
    void safetyIncidentEscalatesToUrgentTicketAndSuspendsOffender() throws Exception {
        EventEnvelope<DomainPayloads.SessionSafetyReportedPayload> envelope = EventEnvelope.of(
                EventTopics.SESSION_SAFETY_REPORTED,
                "session-service",
                new DomainPayloads.SessionSafetyReportedPayload(
                        901L,
                        77L,
                        25L,
                        88L,
                        "HARASSMENT",
                        "CRITICAL",
                        "Inappropriate verbal harassment during live session.",
                        true
                )
        );
        String rawEnvelope = objectMapper.writeValueAsString(envelope);

        // Deliver twice to verify idempotency
        safetyReportListener.onSessionSafetyReported(rawEnvelope);
        safetyReportListener.onSessionSafetyReported(rawEnvelope);

        var urgentReports = reportRepository.searchReports(ReportPriority.URGENT, null, null);
        assertThat(urgentReports).hasSize(1);
        Long reportId = urgentReports.get(0).getId();
        assertThat(urgentReports.get(0).getReportedUserId()).isEqualTo(88L);
        assertThat(urgentReports.get(0).getSessionId()).isEqualTo(77L);

        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.ADMIN_URGENT_SAFETY_ALERT.equals(e.getEventType()));

        String studentToken = TestJwtFactory.createToken(25L, "student@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));
        String adminToken = TestJwtFactory.createToken(1L, "admin@college.edu.in", PortalType.ADMIN, List.of("ADMIN", "SUPER_ADMIN"));

        // Student cannot access Faculty Admin report queue
        mockMvc.perform(get("/api/admin/reports")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Admin lists URGENT safety reports
        MvcResult listRes = mockMvc.perform(get("/api/admin/reports")
                        .param("priority", "URGENT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(reportId))
                .andExpect(jsonPath("$.data[0].priority").value("URGENT"))
                .andReturn();

        JsonNode listJson = objectMapper.readTree(listRes.getResponse().getContentAsString());
        assertThat(listJson.path("data").get(0).path("incidentSnapshotJson").asText()).contains("HARASSMENT");

        // Admin suspends reported user for 7 days
        mockMvc.perform(post("/api/admin/reports/{id}/action", reportId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ModerationActionRequest(ModerationActionType.SUSPEND_7D, "Confirmed harassment in session #77"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actionType").value("SUSPEND_7D"))
                .andExpect(jsonPath("$.data.targetUserId").value(88));

        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.REPORT_ACTION_TAKEN.equals(e.getEventType()))
                .anyMatch(e -> EventTopics.ADMIN_USER_SUSPENDED.equals(e.getEventType()));

        assertThat(auditLogRepository.findAll())
                .anyMatch(a -> "MODERATION_SUSPEND_7D".equals(a.getAction()));
    }
}
