package com.educhain.admin;

import com.educhain.admin.client.MentorshipGatewayPort;
import com.educhain.admin.domain.AnnouncementPortal;
import com.educhain.admin.dto.AdminMentorApplicationDto;
import com.educhain.admin.dto.AdminMentorDecisionRequest;
import com.educhain.admin.dto.CreateAnnouncementRequest;
import com.educhain.admin.dto.SuspendUserRequest;
import com.educhain.admin.repository.OutboxEventRepository;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminGovernanceIntegrationTest {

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
    private OutboxEventRepository outboxEventRepository;

    @MockitoBean
    private MentorshipGatewayPort mentorshipGatewayPort;

    @Test
    void mentorApprovalsSuspensionsAnnouncementsAuditAndAnalyticsWorkEndToEnd() throws Exception {
        String adminToken = TestJwtFactory.createToken(1L, "admin@college.edu.in", PortalType.ADMIN, List.of("ADMIN", "SUPER_ADMIN"));
        String studentToken = TestJwtFactory.createToken(25L, "student@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));

        var pendingApp = new AdminMentorApplicationDto(
                55L, 41L, "Aditya Deshmukh", "SENIOR_STUDENT", "Final Year CSE",
                List.of("Java", "System Design"), "SIH Winner", List.of(), "Ready to mentor juniors",
                "SUBMITTED", null, null, null, Instant.now(), Instant.now()
        );
        var approvedApp = new AdminMentorApplicationDto(
                55L, 41L, "Aditya Deshmukh", "SENIOR_STUDENT", "Final Year CSE",
                List.of("Java", "System Design"), "SIH Winner", List.of(), "Ready to mentor juniors",
                "APPROVED", 1L, "Verified credentials", Instant.now(), Instant.now(), Instant.now()
        );

        when(mentorshipGatewayPort.listApplications("SUBMITTED")).thenReturn(List.of(pendingApp));
        when(mentorshipGatewayPort.decideApplication(55L, 1L, true, "Verified credentials")).thenReturn(approvedApp);

        // 1. Mentor application list & approval
        mockMvc.perform(get("/api/admin/mentors/applications")
                        .param("status", "SUBMITTED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].applicantName").value("Aditya Deshmukh"));

        mockMvc.perform(post("/api/admin/mentors/applications/55/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdminMentorDecisionRequest(true, "Verified credentials"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // 2. Direct user suspension, history, and reinstatement
        mockMvc.perform(post("/api/admin/users/88/suspend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SuspendUserRequest(7, "Repeated spam in peer chat"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actionType").value("SUSPEND_7D"));

        mockMvc.perform(get("/api/admin/users/moderation-history/88")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actions[0].actionType").value("SUSPEND_7D"));

        mockMvc.perform(post("/api/admin/users/88/unsuspend")
                        .param("note", "Appeal accepted")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actionType").value("UNSUSPEND"));

        // 3. Campus announcements (Admin publish + Student read + Admin deactivate)
        MvcResult annRes = mockMvc.perform(post("/api/admin/announcements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAnnouncementRequest(
                                "Placement Mock Interviews Open",
                                "Book your 1:1 mock interview slots with verified final-year mentors.",
                                AnnouncementPortal.ALL,
                                null
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.title").value("Placement Mock Interviews Open"))
                .andReturn();
        Long annId = objectMapper.readTree(annRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/admin/announcements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(annId));

        mockMvc.perform(delete("/api/admin/announcements/{id}", annId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // 4. Audit logs & Analytics
        mockMvc.perform(get("/api/admin/audit-logs")
                        .param("action", "MENTOR_APPLICATION_APPROVED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].entityId").value("55"));

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSuspensions").isNumber());

        mockMvc.perform(get("/api/admin/analytics/trends")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].mentorsApproved").isNumber());

        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.ADMIN_USER_SUSPENDED.equals(e.getEventType()))
                .anyMatch(e -> EventTopics.ADMIN_ANNOUNCEMENT.equals(e.getEventType()));
    }
}
