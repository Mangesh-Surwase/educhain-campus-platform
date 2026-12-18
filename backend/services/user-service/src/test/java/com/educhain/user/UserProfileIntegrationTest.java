package com.educhain.user;

import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.user.repository.OutboxEventRepository;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserProfileIntegrationTest {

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
    private OutboxEventRepository outboxEventRepository;

    @Test
    void departmentsEndpointIsPublicAndReturnsSeededDepartments() throws Exception {
        mockMvc.perform(get("/api/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(9))
                .andExpect(jsonPath("$.data[0].code").value("COMP"));
    }

    @Test
    void unauthenticatedProfileAccessReturns401() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void onboardingPrivacyAndBlockingFlowWorksEndToEnd() throws Exception {
        String riyaToken = TestJwtFactory.createToken(101L, "riya@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));
        String adityaToken = TestJwtFactory.createToken(102L, "aditya@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));

        String onboardingBody = """
                {
                  "fullName": "Riya Sharma",
                  "displayName": "Riya",
                  "prnNumber": "PRN2026101",
                  "departmentId": 1,
                  "yearOfStudy": 2,
                  "division": "A",
                  "bio": "SE Computer Engineering student passionate about Figma and UI design.",
                  "skillsKnownSummary": ["Figma", "UI/UX"],
                  "skillsWantedSummary": ["Spring Boot", "React"],
                  "languages": ["English", "Marathi"],
                  "githubUrl": "https://github.com/riya-ui"
                }
                """;

        mockMvc.perform(put("/api/users/me/onboarding")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + riyaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(onboardingBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.data.profileCompleteness").value(90))
                .andExpect(jsonPath("$.data.departmentCode").value("COMP"))
                .andExpect(jsonPath("$.data.transcriptSlug").isNotEmpty());

        assertThat(outboxEventRepository.findAll())
                .extracting("eventType")
                .contains("profile.updated");

        // Duplicate PRN check on another user -> 409 CONFLICT
        String dupPrnBody = onboardingBody.replace("Riya Sharma", "Aditya Patil");
        mockMvc.perform(put("/api/users/me/onboarding")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adityaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dupPrnBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));

        // Privacy toggle hides yearOfStudy from peer viewer
        mockMvc.perform(put("/api/users/me/privacy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + riyaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "showEmail": false,
                                  "showYear": false,
                                  "showCredits": true,
                                  "showInLeaderboard": true,
                                  "showTranscript": true,
                                  "searchable": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.showYear").value(false));

        mockMvc.perform(get("/api/users/101")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adityaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Riya Sharma"))
                .andExpect(jsonPath("$.data.yearOfStudy").isEmpty());

        // Block user -> peer gets 403 USER_BLOCKED
        mockMvc.perform(post("/api/users/102/block")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + riyaToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/101")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adityaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("USER_BLOCKED"));

        // Self-block rejected
        mockMvc.perform(post("/api/users/101/block")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + riyaToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }
}
