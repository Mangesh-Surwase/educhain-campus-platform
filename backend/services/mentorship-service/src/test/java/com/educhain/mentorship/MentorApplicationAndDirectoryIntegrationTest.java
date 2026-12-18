package com.educhain.mentorship;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.domain.MentorType;
import com.educhain.mentorship.dto.MentorApplicationDecisionRequest;
import com.educhain.mentorship.dto.SubmitMentorApplicationRequest;
import com.educhain.mentorship.dto.UpdateMentorProfileRequest;
import com.educhain.mentorship.repository.OutboxEventRepository;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MentorApplicationAndDirectoryIntegrationTest {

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
    private InternalServiceTokenService internalTokenService;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @MockitoBean
    private UserGatewayPort userGatewayPort;

    @Test
    void mentorApplicationApprovalCreatesProfileAndOutboxAndEnablesDirectoryAndImpact() throws Exception {
        long mentorUserId = 201L;
        long studentUserId = 202L;

        when(userGatewayPort.getUserSummary(mentorUserId)).thenReturn(Optional.of(
                new UserGatewayPort.UserSummary(mentorUserId, "Sneha Kulkarni", 1L, "CSE", 4, null, true, new BigDecimal("98.5"))
        ));

        String pendingMentorJwt = TestJwtFactory.createToken(mentorUserId, "sneha@college.edu.in", PortalType.MENTOR, List.of("STUDENT"));
        String studentJwt = TestJwtFactory.createToken(studentUserId, "riya@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));

        SubmitMentorApplicationRequest submitReq = new SubmitMentorApplicationRequest(
                MentorType.SENIOR_STUDENT,
                "Final Year CSE • Placed at TCS Digital",
                List.of("DSA", "System Design", "TCS Digital Prep"),
                "Winner of Smart India Hackathon 2025",
                List.of("file-proof-1"),
                "Want to help juniors crack placements and build clean backend systems."
        );

        // Student portal token cannot submit mentor application
        mockMvc.perform(post("/api/mentorship/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(submitReq)))
                .andExpect(status().isForbidden());

        // Pending mentor submits application
        MvcResult createResult = mockMvc.perform(post("/api/mentorship/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingMentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(submitReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.applicantName").value("Sneha Kulkarni"))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long applicationId = createdJson.path("data").path("id").asLong();

        // Duplicate application blocked
        mockMvc.perform(post("/api/mentorship/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingMentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(submitReq)))
                .andExpect(status().isConflict());

        // Applicant checks status
        mockMvc.perform(get("/api/mentorship/applications/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + pendingMentorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(applicationId));

        // Internal/admin approves application
        MentorApplicationDecisionRequest decision = new MentorApplicationDecisionRequest(true, 999L, "Strong placement & hackathon record");
        mockMvc.perform(post("/internal/mentorship/applications/{id}/decision", applicationId)
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("admin-service"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(decision)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.MENTOR_APPLICATION_APPROVED.equals(e.getEventType())
                        && e.getPayloadJson().contains("\"userId\":" + mentorUserId));

        // Approved mentor updates profile
        String approvedMentorJwt = TestJwtFactory.createToken(mentorUserId, "sneha@college.edu.in", PortalType.MENTOR, List.of("STUDENT", "MENTOR"));
        UpdateMentorProfileRequest profileReq = new UpdateMentorProfileRequest(
                "Final Year CSE • TCS Digital & System Design Mentor",
                List.of("DSA", "System Design", "Java"),
                "Structured weekly goals with mock interviews",
                List.of("English", "Marathi"),
                4,
                true
        );

        mockMvc.perform(put("/api/mentorship/mentors/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedMentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maxActiveMentees").value(4))
                .andExpect(jsonPath("$.data.headline").value("Final Year CSE • TCS Digital & System Design Mentor"));

        // Student browses mentor directory
        mockMvc.perform(get("/api/mentorship/mentors")
                        .param("expertise", "System Design")
                        .param("acceptingMentees", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].userId").value(mentorUserId))
                .andExpect(jsonPath("$.data[0].fullName").value("Sneha Kulkarni"));

        // Mentor views impact stats
        mockMvc.perform(get("/api/mentorship/mentors/me/impact")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + approvedMentorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maxActiveMentees").value(4))
                .andExpect(jsonPath("$.data.activeMenteesCount").value(0));
    }
}
