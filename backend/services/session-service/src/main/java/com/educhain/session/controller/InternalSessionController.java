package com.educhain.session.controller;

import com.educhain.session.dto.ReputationSummaryDto;
import com.educhain.session.dto.SessionInternalDto;
import com.educhain.session.entity.Session;
import com.educhain.session.service.ReputationService;
import com.educhain.session.service.SessionLifecycleService;
import com.educhain.session.service.SessionProvisioningService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * Internal session & reputation snapshots protected by {@code InternalAuthFilter} for downstream services.
 */
@RestController
@RequestMapping("/internal/sessions")
@RequiredArgsConstructor
public class InternalSessionController {

    private final SessionLifecycleService lifecycleService;
    private final ReputationService reputationService;
    private final SessionProvisioningService provisioningService;

    @GetMapping("/{id}")
    public SessionInternalDto getSession(@PathVariable Long id) {
        return lifecycleService.getInternalSession(id);
    }

    @GetMapping("/by-booking/{bookingId}")
    public SessionInternalDto getByBooking(@PathVariable Long bookingId) {
        return lifecycleService.getInternalByBookingId(bookingId);
    }

    @GetMapping("/users/{userId}/reputation")
    public ReputationSummaryDto getReputation(@PathVariable Long userId) {
        return reputationService.getSummary(userId);
    }

    @PostMapping("/broadcasts")
    public ProvisionResponse provisionBroadcast(@RequestBody BroadcastProvisionRequest req) {
        Session session = provisioningService.provisionBroadcastRoom(
                req.hostId(), req.title(), req.scheduledStart(), req.durationMinutes(), req.maxCapacity());
        return new ProvisionResponse(session.getId(), session.getRoomName());
    }

    @PostMapping("/office-hours")
    public ProvisionResponse provisionOfficeHour(@RequestBody OfficeHourProvisionRequest req) {
        Session session = provisioningService.provisionOfficeHourRoom(
                req.mentorId(), req.studentId(), req.scheduledStart(), req.scheduledEnd(), req.topic());
        return new ProvisionResponse(session.getId(), session.getRoomName());
    }

    @PostMapping("/{sessionId}/participants/{userId}")
    public void addParticipant(@PathVariable Long sessionId, @PathVariable Long userId) {
        provisioningService.addBroadcastParticipant(sessionId, userId);
    }

    @DeleteMapping("/{sessionId}/participants/{userId}")
    public void removeParticipant(@PathVariable Long sessionId, @PathVariable Long userId) {
        provisioningService.removeBroadcastParticipant(sessionId, userId);
    }

    @PostMapping("/{sessionId}/cancel")
    public void cancelSession(@PathVariable Long sessionId) {
        provisioningService.cancelSessionById(sessionId);
    }

    public record BroadcastProvisionRequest(
            Long hostId, String title, Instant scheduledStart, int durationMinutes, int maxCapacity) {
    }

    public record OfficeHourProvisionRequest(
            Long mentorId, Long studentId, Instant scheduledStart, Instant scheduledEnd, String topic) {
    }

    public record ProvisionResponse(Long sessionId, String roomName) {
    }
}
