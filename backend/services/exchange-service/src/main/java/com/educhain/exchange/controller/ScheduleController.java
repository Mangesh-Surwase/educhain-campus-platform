package com.educhain.exchange.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.exchange.dto.BookingDto;
import com.educhain.exchange.dto.FreeSlotDto;
import com.educhain.exchange.dto.ProposeSlotsRequest;
import com.educhain.exchange.dto.ReasonRequest;
import com.educhain.exchange.dto.RescheduleBookingRequest;
import com.educhain.exchange.dto.SlotProposalDto;
import com.educhain.exchange.service.FreeSlotService;
import com.educhain.exchange.service.SchedulingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * REST endpoints for IST free-slot lookup, conflict-locked bookings, rescheduling, and ICS export (Section 12.8).
 */
@RestController
@RequestMapping("/api/schedule")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
@Tag(name = "Schedule & Bookings", description = "Free IST slots, slot proposals, bookings, reschedule, cancel, and .ics download")
public class ScheduleController {

    private final FreeSlotService freeSlotService;
    private final SchedulingService schedulingService;

    @GetMapping("/free-slots")
    @Operation(summary = "Compute conflict-free IST booking slots for a campus peer")
    public ApiResponse<List<FreeSlotDto>> freeSlots(
            @RequestParam Long userId,
            @RequestParam Instant from,
            @RequestParam Instant to,
            @RequestParam(defaultValue = "60") int durationMin
    ) {
        return ApiResponse.ok(freeSlotService.computeFreeSlots(userId, from, to, durationMin));
    }

    @PostMapping("/proposals")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Propose 1–5 meeting windows on an accepted exchange request")
    public ApiResponse<List<SlotProposalDto>> proposeSlots(
            CurrentUser user,
            @Valid @RequestBody ProposeSlotsRequest body
    ) {
        return ApiResponse.ok(schedulingService.proposeSlots(user.userId(), body));
    }

    @PostMapping("/proposals/{id}/accept")
    @Operation(summary = "Confirm a proposed slot under conflict locks and create a CONFIRMED booking")
    public ApiResponse<BookingDto> acceptProposal(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(schedulingService.acceptProposal(user.userId(), id));
    }

    @PostMapping("/bookings/{id}/reschedule")
    @Operation(summary = "Reschedule a confirmed booking (maximum 2 reschedules per booking)")
    public ApiResponse<BookingDto> reschedule(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody RescheduleBookingRequest body
    ) {
        return ApiResponse.ok(schedulingService.rescheduleBooking(user.userId(), id, body));
    }

    @PostMapping("/bookings/{id}/cancel")
    @Operation(summary = "Cancel a confirmed booking respecting the 2-hour policy")
    public ApiResponse<BookingDto> cancel(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ReasonRequest body
    ) {
        return ApiResponse.ok(schedulingService.cancelBooking(user.userId(), id, body));
    }

    @GetMapping("/bookings/me")
    @Operation(summary = "List upcoming and recent bookings for the current user")
    public ApiResponse<List<BookingDto>> myBookings(
            CurrentUser user,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        return ApiResponse.ok(schedulingService.listMyBookings(user.userId(), from, to));
    }

    @GetMapping(value = "/bookings/{id}/ics", produces = "text/calendar")
    @Operation(summary = "Download RFC 5545 .ics calendar file for a booking")
    public ResponseEntity<byte[]> downloadIcs(CurrentUser user, @PathVariable Long id) {
        String ics = schedulingService.buildIcsForBooking(user.userId(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"educhain-session-" + id + ".ics\"")
                .contentType(MediaType.parseMediaType("text/calendar; charset=utf-8"))
                .body(ics.getBytes(StandardCharsets.UTF_8));
    }
}
