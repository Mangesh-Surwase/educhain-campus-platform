package com.educhain.mentorship;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.domain.ActionItemStatus;
import com.educhain.mentorship.domain.NoteType;
import com.educhain.mentorship.domain.NoteVisibility;
import com.educhain.mentorship.domain.VerificationTaskOutcome;
import com.educhain.mentorship.dto.CompleteMentorshipRequest;
import com.educhain.mentorship.dto.CreateActionItemRequest;
import com.educhain.mentorship.dto.CreateCheckInRequest;
import com.educhain.mentorship.dto.CreateMentorNoteRequest;
import com.educhain.mentorship.dto.CreateMentorshipRequestDto;
import com.educhain.mentorship.dto.CreateMilestoneRequest;
import com.educhain.mentorship.dto.CreateVerificationTaskRequest;
import com.educhain.mentorship.dto.DecideVerificationTaskRequest;
import com.educhain.mentorship.dto.SubmitVerificationTaskRequest;
import com.educhain.mentorship.dto.UpdateActionItemStatusRequest;
import com.educhain.mentorship.entity.MentorProfile;
import com.educhain.mentorship.repository.MentorProfileRepository;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MentorshipWorkspaceIntegrationTest {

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
    private MentorProfileRepository profileRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @MockitoBean
    private UserGatewayPort userGatewayPort;

    private MentorProfile seedMentor(long mentorId, int maxActiveMentees) {
        Instant now = Instant.now();
        MentorProfile profile = new MentorProfile();
        profile.setUserId(mentorId);
        profile.setTenantId(1L);
        profile.setHeadline("Senior Placement Mentor");
        profile.setExpertiseAreasJson("[\"DSA\",\"System Design\"]");
        profile.setLanguagesJson("[\"English\"]");
        profile.setMaxActiveMentees(maxActiveMentees);
        profile.setAcceptingMentees(true);
        profile.setMentorPoints(0);
        profile.setTotalHours(BigDecimal.ZERO);
        profile.setRating(BigDecimal.ZERO);
        profile.setVerificationsCompleted(0);
        profile.setBroadcastsHosted(0);
        profile.setCreatedAt(now);
        profile.setUpdatedAt(now);
        return profileRepository.save(profile);
    }

    @Test
    void mentorshipWorkspaceLifecycleCapacityAndPrivateNotesEnforced() throws Exception {
        long mentorId = 301L;
        long menteeId = 302L;
        long secondStudentId = 303L;
        seedMentor(mentorId, 1);

        when(userGatewayPort.getUserSummary(mentorId)).thenReturn(Optional.of(
                new UserGatewayPort.UserSummary(mentorId, "Aditya Deshmukh", 1L, "CSE", 4, null, true, new BigDecimal("99.0"))));
        when(userGatewayPort.getUserSummary(menteeId)).thenReturn(Optional.of(
                new UserGatewayPort.UserSummary(menteeId, "Riya Sharma", 1L, "CSE", 2, null, true, new BigDecimal("95.0"))));
        when(userGatewayPort.getUserSummary(secondStudentId)).thenReturn(Optional.of(
                new UserGatewayPort.UserSummary(secondStudentId, "Kabir Mehta", 1L, "IT", 2, null, true, new BigDecimal("92.0"))));

        String mentorJwt = TestJwtFactory.createToken(mentorId, "aditya@college.edu.in", PortalType.MENTOR, List.of("STUDENT", "MENTOR"));
        String menteeJwt = TestJwtFactory.createToken(menteeId, "riya@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));
        String outsiderJwt = TestJwtFactory.createToken(secondStudentId, "kabir@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));

        // Student submits mentorship request
        CreateMentorshipRequestDto reqDto = new CreateMentorshipRequestDto(
                mentorId,
                "Crack TCS Digital Coding Round",
                "Practice 50 medium DSA problems and 2 mock interviews.",
                LocalDate.now().plusWeeks(4)
        );

        MvcResult reqResult = mockMvc.perform(post("/api/mentorship/requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + menteeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long requestId = objectMapper.readTree(reqResult.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Mentor accepts request -> creates active mentorship + initial goal
        MvcResult acceptResult = mockMvc.perform(post("/api/mentorship/requests/{id}/accept", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn();
        long mentorshipId = objectMapper.readTree(acceptResult.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Capacity (maxActiveMentees = 1) blocks second student's request
        mockMvc.perform(post("/api/mentorship/requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqDto)))
                .andExpect(status().isConflict());

        // Outsider cannot read workspace
        mockMvc.perform(get("/api/mentorship/mentorships/{id}", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderJwt))
                .andExpect(status().isForbidden());

        // Mentee reads workspace and finds initial goal
        MvcResult wsResult = mockMvc.perform(get("/api/mentorship/mentorships/{id}", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + menteeJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.goals[0].title").value("Crack TCS Digital Coding Round"))
                .andReturn();
        long goalId = objectMapper.readTree(wsResult.getResponse().getContentAsString()).path("data").path("goals").get(0).path("id").asLong();

        // Add & complete milestone
        MvcResult msResult = mockMvc.perform(post("/api/mentorship/mentorships/{id}/milestones", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateMilestoneRequest(goalId, "Finish Graphs & DP set", LocalDate.now().plusWeeks(1)))))
                .andExpect(status().isCreated())
                .andReturn();
        long milestoneId = objectMapper.readTree(msResult.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/mentorship/milestones/{milestoneId}/complete", milestoneId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + menteeJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completedAt").isNotEmpty());

        // Weekly check-in + action item
        mockMvc.perform(post("/api/mentorship/mentorships/{id}/check-ins", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + menteeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCheckInRequest(1, 5, "Solved 15 array/tree problems", "DP transitions", null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.mood").value(5));

        MvcResult actionRes = mockMvc.perform(post("/api/mentorship/mentorships/{id}/action-items", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateActionItemRequest("Complete 2 timed mock tests", menteeId, LocalDate.now().plusDays(5)))))
                .andExpect(status().isCreated())
                .andReturn();
        long actionItemId = objectMapper.readTree(actionRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/mentorship/action-items/{itemId}", actionItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + menteeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateActionItemStatusRequest(ActionItemStatus.DONE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));

        // Shared rubric note + private mentor note
        mockMvc.perform(post("/api/mentorship/mentorships/{id}/notes", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateMentorNoteRequest("Problem Solving: 4/5, Communication: 5/5", NoteVisibility.SHARED, NoteType.MOCK_INTERVIEW_RUBRIC))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/mentorship/mentorships/{id}/notes", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateMentorNoteRequest("Private observation: needs confidence on system design", NoteVisibility.MENTOR_PRIVATE, NoteType.GENERAL))))
                .andExpect(status().isCreated());

        // Mentee only sees 1 shared note, Mentor sees both 2 notes
        mockMvc.perform(get("/api/mentorship/mentorships/{id}", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + menteeJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notes.length()").value(1));

        mockMvc.perform(get("/api/mentorship/mentorships/{id}", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notes.length()").value(2));

        // Mentor completes mentorship -> awards 25 mentor points + emits mentorship.completed
        mockMvc.perform(post("/api/mentorship/mentorships/{id}/complete", mentorshipId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CompleteMentorshipRequest("Ready for TCS Digital interviews"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        assertThat(profileRepository.findById(mentorId).orElseThrow().getMentorPoints()).isEqualTo(25);
        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.MENTORSHIP_COMPLETED.equals(e.getEventType()));
    }

    @Test
    void verificationTaskFlowUpdatesOutcomeAndMentorImpact() throws Exception {
        long mentorId = 311L;
        long studentId = 312L;
        seedMentor(mentorId, 5);

        String mentorJwt = TestJwtFactory.createToken(mentorId, "mentor311@college.edu.in", PortalType.MENTOR, List.of("STUDENT", "MENTOR"));
        String studentJwt = TestJwtFactory.createToken(studentId, "stu312@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));

        MvcResult assignRes = mockMvc.perform(post("/api/mentorship/verifications/{verificationId}/tasks", 88L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVerificationTaskRequest("Build a REST pagination demo with unit tests", Instant.now().plusSeconds(86400)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.outcome").value("ASSIGNED"))
                .andReturn();
        long taskId = objectMapper.readTree(assignRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/mentorship/verifications/{verificationId}/tasks/{taskId}/submit", 88L, taskId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitVerificationTaskRequest("https://github.com/student/spring-demo"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("SUBMITTED"));

        mockMvc.perform(post("/api/mentorship/verifications/{verificationId}/tasks/{taskId}/outcome", 88L, taskId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DecideVerificationTaskRequest(VerificationTaskOutcome.PASSED))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("PASSED"));

        MentorProfile updated = profileRepository.findById(mentorId).orElseThrow();
        assertThat(updated.getVerificationsCompleted()).isEqualTo(1);
        assertThat(updated.getMentorPoints()).isEqualTo(10);
    }
}
