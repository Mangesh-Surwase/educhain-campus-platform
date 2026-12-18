package com.educhain.mentorship;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.mentorship.client.SessionGatewayPort;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.domain.BroadcastCategory;
import com.educhain.mentorship.domain.TeachingMode;
import com.educhain.mentorship.dto.BookOfficeHourRequest;
import com.educhain.mentorship.dto.CreateBroadcastRequest;
import com.educhain.mentorship.dto.CreateOfficeHourRequest;
import com.educhain.mentorship.dto.RegisterBroadcastRequest;
import com.educhain.mentorship.entity.MentorProfile;
import com.educhain.mentorship.repository.MentorProfileRepository;
import com.educhain.mentorship.repository.OutboxEventRepository;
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
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OfficeHourAndBroadcastIntegrationTest {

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

    @MockitoBean
    private SessionGatewayPort sessionGatewayPort;

    private void seedMentor(long mentorId) {
        if (profileRepository.existsById(mentorId)) return;
        Instant now = Instant.now();
        MentorProfile profile = new MentorProfile();
        profile.setUserId(mentorId);
        profile.setTenantId(1L);
        profile.setHeadline("Placed at TCS Digital • CSE Senior");
        profile.setExpertiseAreasJson("[\"Placement Prep\",\"Java\"]");
        profile.setLanguagesJson("[\"English\"]");
        profile.setMaxActiveMentees(5);
        profile.setAcceptingMentees(true);
        profile.setMentorPoints(0);
        profile.setTotalHours(BigDecimal.ZERO);
        profile.setRating(BigDecimal.ZERO);
        profile.setVerificationsCompleted(0);
        profile.setBroadcastsHosted(0);
        profile.setCreatedAt(now);
        profile.setUpdatedAt(now);
        profileRepository.save(profile);
    }

    @Test
    void officeHourBookingAndCapacityEnforced() throws Exception {
        long mentorId = 401L;
        long student1 = 402L;
        long student2 = 403L;
        seedMentor(mentorId);

        when(userGatewayPort.getUserSummary(mentorId)).thenReturn(Optional.of(
                new UserGatewayPort.UserSummary(mentorId, "Sneha Kulkarni", 1L, "CSE", 4, null, true, new BigDecimal("98.0"))));
        when(sessionGatewayPort.provisionOfficeHourRoom(eq(mentorId), eq(student1), any(), any(), anyString()))
                .thenReturn(Optional.of(9001L));

        String mentorJwt = TestJwtFactory.createToken(mentorId, "sneha401@college.edu.in", PortalType.MENTOR, List.of("STUDENT", "MENTOR"));
        String stu1Jwt = TestJwtFactory.createToken(student1, "stu402@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));
        String stu2Jwt = TestJwtFactory.createToken(student2, "stu403@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));

        CreateOfficeHourRequest createSlot = new CreateOfficeHourRequest(
                "FRIDAY", LocalDate.now().plusDays(2), LocalTime.of(17, 0), LocalTime.of(17, 30),
                1, TeachingMode.ONLINE, "Resume & Mock DSA Review", false);

        MvcResult slotRes = mockMvc.perform(post("/api/mentorship/office-hours")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createSlot)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.capacity").value(1))
                .andReturn();
        long slotId = objectMapper.readTree(slotRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/mentorship/office-hours/{slotId}/book", slotId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stu1Jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookOfficeHourRequest(LocalDate.now().plusDays(2), "Need resume review"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sessionId").value(9001));

        // Capacity = 1 -> second student blocked
        mockMvc.perform(post("/api/mentorship/office-hours/{slotId}/book", slotId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stu2Jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookOfficeHourRequest(LocalDate.now().plusDays(2), "Help"))))
                .andExpect(status().isConflict());

        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.MENTORSHIP_OFFICE_HOUR_BOOKED.equals(e.getEventType()));
    }

    @Test
    void broadcastWebinarLifecycleAndSessionSync() throws Exception {
        long hostId = 411L;
        long studentId = 412L;
        seedMentor(hostId);

        when(userGatewayPort.getUserSummary(hostId)).thenReturn(Optional.of(
                new UserGatewayPort.UserSummary(hostId, "Aditya Deshmukh", 1L, "CSE", 4, null, true, new BigDecimal("99.0"))));
        when(userGatewayPort.getUserSummary(studentId)).thenReturn(Optional.of(
                new UserGatewayPort.UserSummary(studentId, "Riya Sharma", 1L, "CSE", 2, null, true, new BigDecimal("95.0"))));
        when(sessionGatewayPort.provisionBroadcastRoom(eq(hostId), anyString(), any(), anyInt(), anyInt()))
                .thenReturn(Optional.of(9500L));

        String hostJwt = TestJwtFactory.createToken(hostId, "aditya411@college.edu.in", PortalType.MENTOR, List.of("STUDENT", "MENTOR"));
        String stuJwt = TestJwtFactory.createToken(studentId, "riya412@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));

        CreateBroadcastRequest createReq = new CreateBroadcastRequest(
                "How I Cracked TCS Digital & Live Q&A",
                BroadcastCategory.PLACEMENT_EXPERIENCE,
                "TCS Digital",
                "Step-by-step breakdown of NQT coding, technical round, and HR prep.",
                Instant.now().plusSeconds(86400),
                60,
                100
        );

        MvcResult createRes = mockMvc.perform(post("/api/mentorship/broadcasts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sessionId").value(9500))
                .andExpect(jsonPath("$.data.registeredCount").value(0))
                .andReturn();
        long broadcastId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Student registers with Q&A prompt
        mockMvc.perform(post("/api/mentorship/broadcasts/{id}/register", broadcastId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stuJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterBroadcastRequest("How many DSA mediums are expected?"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("REGISTERED"));

        verify(sessionGatewayPort).addBroadcastParticipant(9500L, studentId);

        // Discovery shows registeredByMe=true
        mockMvc.perform(get("/api/mentorship/broadcasts/{id}", broadcastId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stuJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.registeredCount").value(1))
                .andExpect(jsonPath("$.data.registeredByMe").value(true));

        // Host sees attendee question
        mockMvc.perform(get("/api/mentorship/broadcasts/{id}/registrations", broadcastId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].questionPrompt").value("How many DSA mediums are expected?"));

        // Student unregisters
        mockMvc.perform(delete("/api/mentorship/broadcasts/{id}/register", broadcastId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stuJwt))
                .andExpect(status().isOk());

        verify(sessionGatewayPort).removeBroadcastParticipant(9500L, studentId);

        // Host cancels broadcast
        mockMvc.perform(post("/api/mentorship/broadcasts/{id}/cancel", broadcastId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hostJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        verify(sessionGatewayPort).cancelSession(9500L);
        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.MENTORSHIP_BROADCAST_SCHEDULED.equals(e.getEventType()));
    }
}
