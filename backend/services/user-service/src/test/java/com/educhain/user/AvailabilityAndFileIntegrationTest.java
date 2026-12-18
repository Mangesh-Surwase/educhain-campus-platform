package com.educhain.user;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.user.repository.OutboxEventRepository;
import com.educhain.user.service.ObjectStoragePort;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AvailabilityAndFileIntegrationTest {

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
    private InternalServiceTokenService internalTokenService;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ObjectStoragePort objectStoragePort;

    @Test
    void availabilityEnforcesQuarterHourGranularityAndOverlapRejection() throws Exception {
        String token = TestJwtFactory.createToken(201L, "sneha@college.edu.in", PortalType.MENTOR, List.of("MENTOR"));

        // Invalid non-15-min granularity
        mockMvc.perform(put("/api/users/me/availability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"dayOfWeek":1,"startTime":"10:07:00","endTime":"11:00:00","mode":"ONLINE"}]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Overlapping slots on same day -> 409 CONFLICT
        mockMvc.perform(put("/api/users/me/availability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {"dayOfWeek":1,"startTime":"10:00:00","endTime":"11:30:00","mode":"ONLINE"},
                                  {"dayOfWeek":1,"startTime":"11:00:00","endTime":"12:00:00","mode":"CAMPUS"}
                                ]
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));

        // Valid weekly slots + exception
        mockMvc.perform(put("/api/users/me/availability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {"dayOfWeek":1,"startTime":"10:00:00","endTime":"11:00:00","mode":"ONLINE"},
                                  {"dayOfWeek":3,"startTime":"14:30:00","endTime":"16:00:00","mode":"BOTH"}
                                ]
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weeklySlots.length()").value(2));

        mockMvc.perform(post("/api/users/me/availability/exceptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"exceptionDate":"2026-12-10","startTime":"10:00:00","endTime":"11:00:00","type":"BLOCKED"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.type").value("BLOCKED"));

        assertThat(outboxEventRepository.findAll())
                .extracting("eventType")
                .contains("availability.updated");
    }

    @Test
    void fileUploadAchievementsShowcaseTranscriptAndInternalEndpointsWork() throws Exception {
        when(objectStoragePort.createPresignedGetUrl(anyString(), anyString(), anyInt()))
                .thenReturn("http://localhost:9000/signed-url");

        String mentorToken = TestJwtFactory.createToken(202L, "aditya.senior@college.edu.in", PortalType.MENTOR, List.of("MENTOR"));
        String studentToken = TestJwtFactory.createToken(203L, "rohan@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));

        // Complete onboarding first
        MvcResult onboardRes = mockMvc.perform(put("/api/users/me/onboarding")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Aditya Deshmukh",
                                  "prnNumber": "PRN2026202",
                                  "departmentId": 2,
                                  "yearOfStudy": 4,
                                  "division": "A",
                                  "bio": "Final-year IT senior placed at product company, teaching DSA and Spring Boot.",
                                  "skillsKnownSummary": ["DSA", "Spring Boot"],
                                  "skillsWantedSummary": ["System Design"],
                                  "githubUrl": "https://github.com/aditya-dsa"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String slug = objectMapper.readTree(onboardRes.getResponse().getContentAsString())
                .path("data").path("transcriptSlug").asText();

        // Reject invalid MIME type
        MockMultipartFile exeFile = new MockMultipartFile(
                "file", "bad.exe", "application/octet-stream", "abc".getBytes());
        mockMvc.perform(multipart("/api/files")
                        .file(exeFile)
                        .param("bucket", "avatars")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Upload valid avatar
        MockMultipartFile avatarFile = new MockMultipartFile(
                "file", "avatar.png", "image/png", new byte[]{1, 2, 3, 4});
        mockMvc.perform(multipart("/api/users/me/avatar")
                        .file(avatarFile)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profileCompleteness").value(100))
                .andExpect(jsonPath("$.data.avatarFileId").isNotEmpty());

        // Upload certificate proof & attach achievement
        MockMultipartFile certFile = new MockMultipartFile(
                "file", "sih-winner.pdf", "application/pdf", new byte[]{5, 6, 7});
        MvcResult certUpload = mockMvc.perform(multipart("/api/files")
                        .file(certFile)
                        .param("bucket", "mentor-docs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken))
                .andExpect(status().isCreated())
                .andReturn();

        String proofFileId = objectMapper.readTree(certUpload.getResponse().getContentAsString())
                .path("data").path("fileId").asText();

        mockMvc.perform(post("/api/users/me/achievements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Smart India Hackathon Winner",
                                  "category": "HACKATHON",
                                  "issuer": "MoE Innovation Cell",
                                  "achievedDate": "2026-08-20",
                                  "description": "1st place in Software Edition.",
                                  "proofFileId": "%s"
                                }
                                """.formatted(proofFileId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.proofUrl").value("http://localhost:9000/signed-url"));

        // Showcase profile viewed by student
        mockMvc.perform(get("/api/users/202/showcase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").value("http://localhost:9000/signed-url"))
                .andExpect(jsonPath("$.data.achievements[0].title").value("Smart India Hackathon Winner"));

        // Public transcript accessible without auth when showTranscript=true
        mockMvc.perform(get("/api/users/public/transcript/" + slug))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Aditya Deshmukh"))
                .andExpect(jsonPath("$.data.achievements.length()").value(1));

        // Internal endpoint rejects missing token and succeeds with internal JWT
        mockMvc.perform(get("/internal/users/202/summary"))
                .andExpect(status().isUnauthorized());

        String internalJwt = internalTokenService.issueToken("exchange-service");
        mockMvc.perform(get("/internal/users/202/summary")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Aditya Deshmukh"))
                .andExpect(jsonPath("$.onboardingCompleted").value(true));
    }
}
