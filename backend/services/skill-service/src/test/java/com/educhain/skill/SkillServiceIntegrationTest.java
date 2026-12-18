package com.educhain.skill;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.skill.client.InternalUserSummaryDto;
import com.educhain.skill.client.UserSummaryPort;
import com.educhain.skill.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SkillServiceIntegrationTest {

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

    @Autowired
    private InternalServiceTokenService internalTokenService;

    @MockitoBean
    private UserSummaryPort userSummaryPort;

    @BeforeEach
    void setupUsers() {
        when(userSummaryPort.getUserSummary(101L)).thenReturn(new InternalUserSummaryDto(
                101L, "Riya Sharma", 1L, "COMP", 2, null, true, BigDecimal.valueOf(4.9)));
        when(userSummaryPort.getUserSummary(102L)).thenReturn(new InternalUserSummaryDto(
                102L, "Incomplete Student", 1L, "COMP", 1, null, false, BigDecimal.valueOf(5.0)));
        when(userSummaryPort.getUserSummary(103L)).thenReturn(new InternalUserSummaryDto(
                103L, "Arjun Mentor", 1L, "COMP", 4, null, true, BigDecimal.valueOf(5.0)));
    }

    @Test
    void categoriesEndpointReturnsAllTenAppendixACategoriesWithoutLogin() throws Exception {
        mockMvc.perform(get("/api/skills/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(10))
                .andExpect(jsonPath("$.data[0].name").value("Programming"))
                .andExpect(jsonPath("$.data[0].skills").isNotEmpty());
    }

    @Test
    void enforcesOnboardingPortalRateBandsAndOfferOwnershipLifecycle() throws Exception {
        String incompleteToken = TestJwtFactory.createToken(102L, "incomplete@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));
        String studentToken = TestJwtFactory.createToken(101L, "riya@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));
        String otherStudentToken = TestJwtFactory.createToken(103L, "arjun@college.edu.in", PortalType.MENTOR, List.of("MENTOR"));
        String adminToken = TestJwtFactory.createToken(999L, "admin@college.edu.in", PortalType.ADMIN, List.of("ADMIN"));

        String validOfferJson = """
                {
                  "skillId": 1,
                  "title": "Java 21 & Clean OOP Foundations",
                  "description": "Hands-on mentoring covering Java 21 features, collections, streams, and clean OOP design.",
                  "level": "INTERMEDIATE",
                  "mode": "BOTH",
                  "creditRatePerHour": 6.00,
                  "sessionLengthOptions": [30, 60],
                  "tags": ["java", "oop"]
                }
                """;

        // Admin portal rejected on peer skill creation
        mockMvc.perform(post("/api/skills/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOfferJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("WRONG_PORTAL"));

        // Incomplete onboarding rejected
        mockMvc.perform(post("/api/skills/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + incompleteToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOfferJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        // Out-of-band rate rejected (BEGINNER max is 6.00)
        String badRateJson = """
                {
                  "skillId": 1,
                  "title": "Java Basics Out of Rate Band",
                  "description": "Testing beginner rate band enforcement above six credits per hour limit.",
                  "level": "BEGINNER",
                  "mode": "ONLINE",
                  "creditRatePerHour": 9.00,
                  "sessionLengthOptions": [30],
                  "tags": ["java"]
                }
                """;
        mockMvc.perform(post("/api/skills/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badRateJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        // Happy-path create offer
        MvcResult createResult = mockMvc.perform(post("/api/skills/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOfferJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.title").value("Java 21 & Clean OOP Foundations"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long offerId = createdNode.path("data").path("id").asLong();

        // Non-owner cannot modify or delete
        mockMvc.perform(put("/api/skills/offers/" + offerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validOfferJson))
                .andExpect(status().isForbidden());

        // Owner pauses then soft-deletes
        mockMvc.perform(patch("/api/skills/offers/" + offerId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"));

        // Internal service endpoint requires X-Internal-Token
        mockMvc.perform(get("/internal/skills/offers/" + offerId))
                .andExpect(status().isUnauthorized());

        String internalJwt = internalTokenService.issueToken("exchange-service");
        mockMvc.perform(get("/internal/skills/offers/" + offerId)
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offerId").value(offerId))
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(delete("/api/skills/offers/" + offerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isOk());

        assertThat(outboxEventRepository.findAll())
                .extracting(e -> e.getEventType())
                .contains(EventTopics.SKILL_OFFER_CREATED, EventTopics.SKILL_OFFER_UPDATED);
    }

    @Test
    void enforcesMaxTenActiveOffersAndCreatesUrgentBountyNeeds() throws Exception {
        String mentorToken = TestJwtFactory.createToken(103L, "arjun@college.edu.in", PortalType.MENTOR, List.of("MENTOR"));

        for (int i = 1; i <= 10; i++) {
            String offerPayload = String.format("""
                    {
                      "skillId": 1,
                      "title": "Spring Boot Mentoring Slot %d",
                      "description": "Structured mentoring sessions covering REST APIs, JPA, and Flyway migrations #%d.",
                      "level": "ADVANCED",
                      "mode": "ONLINE",
                      "creditRatePerHour": 8.00,
                      "sessionLengthOptions": [30, 60]
                    }
                    """, i, i);
            mockMvc.perform(post("/api/skills/offers")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(offerPayload))
                    .andExpect(status().isCreated());
        }

        // 11th active offer rejected with 409 CONFLICT
        String eleventhOffer = """
                {
                  "skillId": 1,
                  "title": "Eleventh Offer Should Fail",
                  "description": "Exceeds the maximum limit of ten active skill offers per user.",
                  "level": "ADVANCED",
                  "mode": "ONLINE",
                  "creditRatePerHour": 8.00,
                  "sessionLengthOptions": [60]
                }
                """;
        mockMvc.perform(post("/api/skills/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eleventhOffer))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));

        // Create urgent bounty learning need
        String bountyPayload = """
                {
                  "skillId": 1,
                  "title": "Need urgent DBMS Normalization revision",
                  "description": "Exam tomorrow morning, looking for a 60-minute problem solving session on BCNF.",
                  "desiredLevel": "INTERMEDIATE",
                  "urgency": "HIGH",
                  "budgetCredits": 10.00,
                  "bountyOpen": true
                }
                """;
        mockMvc.perform(post("/api/skills/needs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bountyPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.bountyStatus").value("OPEN"))
                .andExpect(jsonPath("$.data.ownerName").value("Arjun Mentor"))
                .andExpect(jsonPath("$.data.expiresAt").isNotEmpty());

        mockMvc.perform(get("/api/skills/needs?onlyBounties=true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].bountyStatus").value("OPEN"));
    }
}
