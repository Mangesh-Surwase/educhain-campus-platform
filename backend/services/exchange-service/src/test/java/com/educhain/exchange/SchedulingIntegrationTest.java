package com.educhain.exchange;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.common.security.jwt.JwksTokenVerifier;
import com.educhain.common.security.model.PortalType;
import com.educhain.common.test.TestJwtFactory;
import com.educhain.exchange.client.InternalAvailabilityDto;
import com.educhain.exchange.client.InternalUserSummaryDto;
import com.educhain.exchange.client.SkillCatalogPort;
import com.educhain.exchange.client.SkillOfferSnapshotDto;
import com.educhain.exchange.client.UserGatewayPort;
import com.educhain.exchange.entity.BookingStatus;
import com.educhain.exchange.entity.ExchangeRequest;
import com.educhain.exchange.entity.ExchangeStatus;
import com.educhain.exchange.entity.ReminderJob;
import com.educhain.exchange.event.ExchangeEventListener;
import com.educhain.exchange.repository.BookingRepository;
import com.educhain.exchange.repository.ExchangeRequestRepository;
import com.educhain.exchange.repository.OutboxEventRepository;
import com.educhain.exchange.repository.ReminderJobRepository;
import com.educhain.exchange.repository.RescheduleLogRepository;
import com.educhain.exchange.service.SchedulingService;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SchedulingIntegrationTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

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
    private ExchangeRequestRepository requestRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private RescheduleLogRepository rescheduleLogRepository;

    @Autowired
    private ReminderJobRepository reminderJobRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private InternalServiceTokenService internalTokenService;

    @Autowired
    private SchedulingService schedulingService;

    @Autowired
    private ExchangeEventListener eventListener;

    @MockitoBean
    private UserGatewayPort userGatewayPort;

    @MockitoBean
    private SkillCatalogPort skillCatalogPort;

    @BeforeEach
    void setupFixtures() {
        reminderJobRepository.deleteAll();
        rescheduleLogRepository.deleteAll();
        bookingRepository.deleteAll();
        requestRepository.deleteAll();
        outboxEventRepository.deleteAll();

        when(userGatewayPort.getUserSummary(101L)).thenReturn(new InternalUserSummaryDto(
                101L, "Riya Sharma", 1L, "COMP", 2, null, true, BigDecimal.valueOf(4.9)));
        when(userGatewayPort.getUserSummary(103L)).thenReturn(new InternalUserSummaryDto(
                103L, "Arjun Mentor", 1L, "COMP", 4, null, true, BigDecimal.valueOf(5.0)));
        when(userGatewayPort.getUserSummary(106L)).thenReturn(new InternalUserSummaryDto(
                106L, "Kiran Student", 1L, "COMP", 2, null, true, BigDecimal.valueOf(4.8)));

        when(userGatewayPort.isBlocked(101L, 103L)).thenReturn(false);
        when(userGatewayPort.isBlocked(106L, 103L)).thenReturn(false);

        when(skillCatalogPort.getOfferSnapshot(501L)).thenReturn(new SkillOfferSnapshotDto(
                501L, 103L, 1L, "Java", "Spring Boot Microservices", "ADVANCED", "ONLINE",
                BigDecimal.valueOf(8), List.of(30, 45, 60), "ACTIVE", "ADVANCED"));
    }

    @Test
    void supportsFreeSlotsConflictLockedBookingRescheduleIcsRemindersAndCancellation() throws Exception {
        LocalDate targetIstDate = LocalDate.now(IST).plusDays(3);
        int dow = targetIstDate.getDayOfWeek().getValue();

        when(userGatewayPort.getAvailability(103L)).thenReturn(new InternalAvailabilityDto(
                List.of(new InternalAvailabilityDto.WeeklySlot(1L, dow, "17:00", "20:00", "ONLINE")),
                List.of(new InternalAvailabilityDto.AvailabilityException(
                        2L, targetIstDate.toString(), "18:30", "19:00", "BLOCKED"))
        ));

        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        String learner2Token = token(106L, "kiran@college.edu.in", PortalType.STUDENT, "STUDENT");
        String mentorToken = token(103L, "arjun@college.edu.in", PortalType.MENTOR, "MENTOR");

        Instant rangeFrom = targetIstDate.atStartOfDay(IST).toInstant();
        Instant rangeTo = targetIstDate.plusDays(1).atStartOfDay(IST).toInstant();

        // Free slots before booking respect BLOCKED 18:30-19:00 exception
        MvcResult freeRes = mockMvc.perform(get("/api/schedule/free-slots")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .param("userId", "103")
                        .param("from", rangeFrom.toString())
                        .param("to", rangeTo.toString())
                        .param("durationMin", "60"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].istStartTime").value("17:00"))
                .andReturn();

        JsonNode freeSlots = objectMapper.readTree(freeRes.getResponse().getContentAsString()).path("data");
        List<String> starts = new java.util.ArrayList<>();
        freeSlots.forEach(node -> starts.add(node.path("istStartTime").asText()));
        assertThat(starts).contains("17:00", "17:30", "19:00").doesNotContain("18:00", "18:30");

        Instant slotStart = Instant.parse(freeSlots.get(0).path("startAt").asText());
        Instant slotEnd = Instant.parse(freeSlots.get(0).path("endAt").asText());

        // 1. Learner 1 creates and Mentor accepts with proposed slot
        long req1Id = createAndAcceptRequest(learnerToken, mentorToken, slotStart, slotEnd);
        JsonNode req1Detail = getDetail(learnerToken, req1Id);
        long proposal1Id = req1Detail.path("slotProposals").get(0).path("id").asLong();

        // Learner 1 accepts slot proposal -> CONFIRMED booking + SCHEDULED request + H24/H1/M10 reminders
        MvcResult confirmRes = mockMvc.perform(post("/api/schedule/proposals/{id}/accept", proposal1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.teacherName").value("Arjun Mentor"))
                .andExpect(jsonPath("$.data.learnerName").value("Riya Sharma"))
                .andReturn();

        long booking1Id = objectMapper.readTree(confirmRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        assertThat(requestRepository.findById(req1Id).orElseThrow().getStatus()).isEqualTo(ExchangeStatus.SCHEDULED);
        assertThat(reminderJobRepository.findAll()).hasSize(3);
        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.SCHEDULE_SLOT_CONFIRMED.equals(e.getEventType()));

        // Free slots now exclude booked 17:00-18:00 +/- 10-min buffer (so 17:00, 17:30, 18:00 are unavailable)
        MvcResult afterBookFreeRes = mockMvc.perform(get("/api/schedule/free-slots")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learner2Token)
                        .param("userId", "103")
                        .param("from", rangeFrom.toString())
                        .param("to", rangeTo.toString())
                        .param("durationMin", "60"))
                .andExpect(status().isOk())
                .andReturn();
        List<String> remainingStarts = new java.util.ArrayList<>();
        objectMapper.readTree(afterBookFreeRes.getResponse().getContentAsString()).path("data")
                .forEach(n -> remainingStarts.add(n.path("istStartTime").asText()));
        assertThat(remainingStarts).contains("19:00").doesNotContain("17:00", "17:30", "18:00");

        // 2. Learner 2 overlapping proposal (inside 10-min buffer!) is rejected with 409 SLOT_UNAVAILABLE
        Instant overlapStart = slotEnd.plus(5, ChronoUnit.MINUTES);
        Instant overlapEnd = overlapStart.plus(60, ChronoUnit.MINUTES);
        long req2Id = createAndAcceptRequest(learner2Token, mentorToken, overlapStart, overlapEnd);
        long proposal2Id = getDetail(learner2Token, req2Id).path("slotProposals").get(0).path("id").asLong();

        mockMvc.perform(post("/api/schedule/proposals/{id}/accept", proposal2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learner2Token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("SLOT_UNAVAILABLE"));

        // 3. Internal booking endpoint check
        String internalToken = internalTokenService.issueToken("session-service");
        mockMvc.perform(get("/internal/schedule/bookings/{id}", booking1Id))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/internal/schedule/bookings/{id}", booking1Id)
                        .header(InternalAuthFilter.INTERNAL_HEADER, internalToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(booking1Id))
                .andExpect(jsonPath("$.teacherId").value(103));

        // 4. Download RFC 5545 .ics calendar invite
        MvcResult icsRes = mockMvc.perform(get("/api/schedule/bookings/{id}/ics", booking1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"educhain-session-" + booking1Id + ".ics\""))
                .andExpect(content().contentTypeCompatibleWith("text/calendar"))
                .andReturn();
        String ics = icsRes.getResponse().getContentAsString();
        assertThat(ics).contains("BEGIN:VCALENDAR", "BEGIN:VEVENT", "SUMMARY:EduChain: Spring Boot Microservices", "END:VEVENT");

        // 5. Reschedule twice succeeds, 3rd reschedule rejected
        Instant resched1Start = slotStart.plus(2, ChronoUnit.HOURS);
        mockMvc.perform(post("/api/schedule/bookings/{id}/reschedule", booking1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startAt": "%s", "endAt": "%s", "reason": "Moved to evening"}
                                """.formatted(resched1Start, resched1Start.plus(60, ChronoUnit.MINUTES))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rescheduleCount").value(1));

        Instant resched2Start = resched1Start.plus(24, ChronoUnit.HOURS);
        mockMvc.perform(post("/api/schedule/bookings/{id}/reschedule", booking1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startAt": "%s", "endAt": "%s", "reason": "Moved one day ahead"}
                                """.formatted(resched2Start, resched2Start.plus(60, ChronoUnit.MINUTES))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rescheduleCount").value(2));
        assertThat(rescheduleLogRepository.findByBookingIdOrderByCreatedAtAsc(booking1Id)).hasSize(2);

        Instant resched3Start = resched2Start.plus(24, ChronoUnit.HOURS);
        mockMvc.perform(post("/api/schedule/bookings/{id}/reschedule", booking1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startAt": "%s", "endAt": "%s"}
                                """.formatted(resched3Start, resched3Start.plus(60, ChronoUnit.MINUTES))))
                .andExpect(status().isConflict());

        // 6. Due reminders trigger outbox event
        ReminderJob dueJob = reminderJobRepository.findAll().get(0);
        dueJob.setRemindAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        reminderJobRepository.save(dueJob);
        assertThat(schedulingService.dispatchDueReminders()).isEqualTo(1);
        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> EventTopics.SCHEDULE_REMINDER_DUE.equals(e.getEventType()));

        // 7. Cancel booking cancels linked request and clears remaining reminders
        mockMvc.perform(post("/api/schedule/bookings/{id}/cancel", booking1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Lab exam conflict"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        assertThat(requestRepository.findById(req1Id).orElseThrow().getStatus()).isEqualTo(ExchangeStatus.CANCELLED);
        assertThat(bookingRepository.findById(booking1Id).orElseThrow().getStatus()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    void processesOfficeHourAndUserSuspensionEventsIdempotently() throws Exception {
        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        MvcResult createRes = mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 501, "message": "Preparing for microservice interview", "estimatedMinutes": 60}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long reqId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Suspend user 101 -> cancels pending request idempotently
        EventEnvelope<DomainPayloads.UserSuspendedPayload> suspendedEnvelope = EventEnvelope.of(
                EventTopics.USER_SUSPENDED,
                "admin-service",
                new DomainPayloads.UserSuspendedPayload(101L, "Policy violation", Instant.now().plus(7, ChronoUnit.DAYS))
        );
        String suspendedRaw = objectMapper.writeValueAsString(suspendedEnvelope);
        eventListener.onUserSuspended(suspendedRaw);
        eventListener.onUserSuspended(suspendedRaw);

        assertThat(requestRepository.findById(reqId).orElseThrow().getStatus()).isEqualTo(ExchangeStatus.CANCELLED);

        // Office hour booked event creates OFFICE_HOUR booking idempotently
        Instant officeStart = Instant.now().plus(5, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        ExchangeEventListener.OfficeHourBookedPayload ohPayload =
                new ExchangeEventListener.OfficeHourBookedPayload(
                        reqId, 103L, 106L, officeStart, officeStart.plus(30, ChronoUnit.MINUTES));
        EventEnvelope<ExchangeEventListener.OfficeHourBookedPayload> ohEnvelope = EventEnvelope.of(
                EventTopics.MENTORSHIP_OFFICE_HOUR_BOOKED, "mentorship-service", ohPayload);
        String ohRaw = objectMapper.writeValueAsString(ohEnvelope);
        eventListener.onOfficeHourBooked(ohRaw);
        eventListener.onOfficeHourBooked(ohRaw);

        assertThat(bookingRepository.findAll()).hasSize(1);
    }

    @Test
    void completesScheduledExchangeWhenSessionCompletedEventArrives() throws Exception {
        LocalDate targetIstDate = LocalDate.now(IST).plusDays(4);
        int dow = targetIstDate.getDayOfWeek().getValue();
        when(userGatewayPort.getAvailability(103L)).thenReturn(new InternalAvailabilityDto(
                List.of(new InternalAvailabilityDto.WeeklySlot(1L, dow, "17:00", "20:00", "ONLINE")),
                List.of()
        ));

        String learnerToken = token(101L, "riya@college.edu.in", PortalType.STUDENT, "STUDENT");
        String mentorToken = token(103L, "arjun@college.edu.in", PortalType.MENTOR, "MENTOR");
        Instant start = targetIstDate.atTime(17, 0).atZone(IST).toInstant();
        Instant end = start.plus(60, ChronoUnit.MINUTES);

        long reqId = createAndAcceptRequest(learnerToken, mentorToken, start, end);
        long proposalId = getDetail(learnerToken, reqId).path("slotProposals").get(0).path("id").asLong();

        mockMvc.perform(post("/api/schedule/proposals/{id}/accept", proposalId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken))
                .andExpect(status().isOk());

        EventEnvelope<DomainPayloads.SessionCompletedPayload> completedEnvelope = EventEnvelope.of(
                EventTopics.SESSION_COMPLETED,
                "session-service",
                new DomainPayloads.SessionCompletedPayload(77L, 103L, 101L, 60, reqId, List.of(103L, 101L))
        );
        String raw = objectMapper.writeValueAsString(completedEnvelope);
        eventListener.onSessionCompleted(raw);
        eventListener.onSessionCompleted(raw);

        assertThat(requestRepository.findById(reqId).orElseThrow().getStatus()).isEqualTo(ExchangeStatus.COMPLETED);
        assertThat(bookingRepository.findByRequestIdAndStatus(reqId, BookingStatus.COMPLETED)).isPresent();
    }

    private long createAndAcceptRequest(String learnerToken, String mentorToken, Instant start, Instant end)
            throws Exception {
        MvcResult createRes = mockMvc.perform(post("/api/exchanges")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + learnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"offerId": 501, "message": "Requesting 1-on-1 Spring Boot session", "estimatedMinutes": 60}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long reqId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/exchanges/{id}/accept", reqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mentorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"proposedSlots": [{"startAt": "%s", "endAt": "%s", "mode": "ONLINE"}]}
                                """.formatted(start, end)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.request.status").value("ACCEPTED"));
        return reqId;
    }

    private JsonNode getDetail(String userToken, long reqId) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/exchanges/{id}", reqId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data");
    }

    private static String token(Long userId, String email, PortalType portal, String role) {
        return TestJwtFactory.createToken(userId, email, portal, List.of(role));
    }
}
