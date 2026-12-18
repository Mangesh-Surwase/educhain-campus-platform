package com.educhain.skill;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.skill.client.InternalAvailabilityDto;
import com.educhain.skill.client.InternalUserSummaryDto;
import com.educhain.skill.client.UserSummaryPort;
import com.educhain.skill.event.SkillEventListener;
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
import java.time.LocalTime;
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
class SkillDiscoveryAndSocialIntegrationTest {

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

    @Autowired
    private SkillEventListener skillEventListener;

    @MockitoBean
    private UserSummaryPort userSummaryPort;

    @BeforeEach
    void setupMocks() {
        when(userSummaryPort.getUserSummary(201L)).thenReturn(new InternalUserSummaryDto(
                201L, "Riya Learner", 1L, "COMP", 2, "avatar-201", true, BigDecimal.valueOf(4.9)));
        when(userSummaryPort.getUserSummary(202L)).thenReturn(new InternalUserSummaryDto(
                202L, "Vikram Teacher", 1L, "COMP", 4, "avatar-202", true, BigDecimal.valueOf(4.8)));
        when(userSummaryPort.getUserSummary(203L)).thenReturn(new InternalUserSummaryDto(
                203L, "Meera Mentor", 2L, "IT", 4, null, true, BigDecimal.valueOf(5.0)));

        when(userSummaryPort.resolvePresignedFileUrl("media-file-1"))
                .thenReturn("http://localhost:9000/skill-media/media-file-1");
        when(userSummaryPort.resolvePresignedFileUrl("proof-file-1"))
                .thenReturn("http://localhost:9000/attachments/proof-file-1");

        when(userSummaryPort.getUserAvailability(201L)).thenReturn(new InternalAvailabilityDto(
                List.of(new InternalAvailabilityDto.SlotDto(1L, 1, LocalTime.of(17, 0), LocalTime.of(19, 0), "BOTH"))));
        when(userSummaryPort.getUserAvailability(202L)).thenReturn(new InternalAvailabilityDto(
                List.of(new InternalAvailabilityDto.SlotDto(2L, 1, LocalTime.of(17, 30), LocalTime.of(19, 0), "ONLINE"))));
    }

    @Test
    void searchMediaLikesCommentsBookmarksVerificationAndEventsWorkEndToEnd() throws Exception {
        String learnerToken = TestJwtFactory.createToken(201L, "riya201@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));
        String teacherToken = TestJwtFactory.createToken(202L, "vikram202@college.edu.in", PortalType.STUDENT, List.of("STUDENT"));
        String mentorToken = TestJwtFactory.createToken(203L, "meera203@college.edu.in", PortalType.MENTOR, List.of("MENTOR"));

        // 1. Create offer by 202
        MvcResult createdOffer = mockMvc.perform(post("/api/skills/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skillId": 1,
                                  "title": "Java Microservices & Spring Boot Deep Dive",
                                  "description": "Production backend patterns, JPA tuning, and Docker deployment walkthrough.",
                                  "level": "ADVANCED",
                                  "mode": "ONLINE",
                                  "creditRatePerHour": 9.00,
                                  "sessionLengthOptions": [30, 60],
                                  "tags": ["spring", "microservices"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long offerId = objectMapper.readTree(createdOffer.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 2. Attach MinIO media & Proof
        mockMvc.perform(post("/api/skills/offers/" + offerId + "/media")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileId": "media-file-1",
                                  "mediaType": "SCREENSHOT",
                                  "caption": "Architecture diagram",
                                  "sortOrder": 0
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.url").value("http://localhost:9000/skill-media/media-file-1"));

        mockMvc.perform(post("/api/skills/offers/" + offerId + "/proofs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CERTIFICATE",
                                  "urlOrFileId": "proof-file-1",
                                  "description": "Spring Professional Certification"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.resolvedUrl").value("http://localhost:9000/attachments/proof-file-1"));

        // 3. Learner searches & filters
        mockMvc.perform(get("/api/skills/offers?q=Microservices&department=COMP")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(offerId))
                .andExpect(jsonPath("$.data[0].thumbnailUrl").value("http://localhost:9000/skill-media/media-file-1"))
                .andExpect(jsonPath("$.meta.totalElements").value(1));

        // 4. Social: Like, Comment & Bookmark
        mockMvc.perform(post("/api/skills/offers/" + offerId + "/like")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.likesCount").value(1));

        MvcResult commentRes = mockMvc.perform(post("/api/skills/offers/" + offerId + "/comments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Do you cover Docker Compose and Flyway too?\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.authorName").value("Riya Learner"))
                .andReturn();
        long commentId = objectMapper.readTree(commentRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/skills/offers/" + offerId + "/bookmark")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/skills/bookmarks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(offerId))
                .andExpect(jsonPath("$.data[0].bookmarkedByMe").value(true));

        // 5. Explainable Suggested Teachers for learning need
        MvcResult needRes = mockMvc.perform(post("/api/skills/needs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "skillId": 1,
                                  "title": "Need Spring Boot help before project review",
                                  "description": "Looking for someone experienced in JPA and REST architecture.",
                                  "desiredLevel": "INTERMEDIATE",
                                  "urgency": "HIGH",
                                  "budgetCredits": 8.00,
                                  "bountyOpen": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long needId = objectMapper.readTree(needRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/skills/needs/" + needId + "/suggestions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].offer.id").value(offerId))
                .andExpect(jsonPath("$.data[0].sharedWeeklySlots").value(3))
                .andExpect(jsonPath("$.data[0].reason").isNotEmpty());

        // 6. Verification Queue (Student rejected on queue, Mentor approves -> stamps badge)
        MvcResult verReqRes = mockMvc.perform(post("/api/skills/offers/" + offerId + "/verification-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacherToken))
                .andExpect(status().isCreated())
                .andReturn();
        long verId = objectMapper.readTree(verReqRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/skills/verification-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/skills/verification-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(verId))
                .andExpect(jsonPath("$.data[0].proofs.length()").value(1));

        mockMvc.perform(post("/api/skills/verification-requests/" + verId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "outcome": "VERIFIED",
                                  "level": "ADVANCED",
                                  "remarks": "Strong architecture diagram and Spring cert."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("VERIFIED"))
                .andExpect(jsonPath("$.data.level").value("ADVANCED"));

        mockMvc.perform(get("/internal/skills/users/202/verified")
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("user-service")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].verifiedLevel").value("ADVANCED"));

        // 7. Consumer updates avgRating & sessionsCount idempotently via EventEnvelope
        String repEvent = objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.REPUTATION_UPDATED,
                "session-service",
                new DomainPayloads.ReputationUpdatedPayload(202L, new BigDecimal("4.85"), 12)
        ));
        skillEventListener.onReputationUpdated(repEvent);

        String sessEvent = objectMapper.writeValueAsString(EventEnvelope.of(
                EventTopics.SESSION_COMPLETED,
                "session-service",
                new DomainPayloads.SessionCompletedPayload(77L, 202L, 201L, 60, 1L, List.of(201L, 202L))
        ));
        skillEventListener.onSessionCompleted(sessEvent);
        skillEventListener.onSessionCompleted(sessEvent); // duplicate ignored

        mockMvc.perform(get("/api/skills/offers/" + offerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.offer.avgRating").value(4.85))
                .andExpect(jsonPath("$.data.offer.sessionsCount").value(1))
                .andExpect(jsonPath("$.data.offer.verifiedLevel").value("ADVANCED"))
                .andExpect(jsonPath("$.data.likedByMe").value(true))
                .andExpect(jsonPath("$.data.comments[0].id").value(commentId));

        // 8. Delete comment & verify outbox emitted social/verification events
        mockMvc.perform(delete("/api/skills/offers/" + offerId + "/comments/" + commentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk());

        assertThat(outboxEventRepository.findAll())
                .extracting(e -> e.getEventType())
                .contains(
                        EventTopics.SKILL_OFFER_LIKED,
                        EventTopics.SKILL_OFFER_COMMENTED,
                        EventTopics.SKILL_VERIFIED
                );

        // 9. Blocked user guard
        when(userSummaryPort.isBlocked(201L, 202L)).thenReturn(true);
        mockMvc.perform(get("/api/skills/offers/" + offerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("USER_BLOCKED"));
    }
}
