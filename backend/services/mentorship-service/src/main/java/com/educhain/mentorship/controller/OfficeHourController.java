package com.educhain.mentorship.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.mentorship.dto.BookOfficeHourRequest;
import com.educhain.mentorship.dto.CreateOfficeHourRequest;
import com.educhain.mentorship.dto.OfficeHourBookingDto;
import com.educhain.mentorship.dto.OfficeHourSlotDto;
import com.educhain.mentorship.service.OfficeHourService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Mentor Office Hours", description = "Manage and book zero-credit mentor office hour slots")
@RestController
@RequestMapping("/api/mentorship/office-hours")
@RequiredArgsConstructor
public class OfficeHourController {

    private final OfficeHourService officeHourService;

    @Operation(summary = "Create a mentor office hour slot")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<OfficeHourSlotDto> create(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateOfficeHourRequest request
    ) {
        return ApiResponse.ok(officeHourService.createSlot(user.userId(), request));
    }

    @Operation(summary = "List active office hour slots (optionally filtered by mentorId)")
    @GetMapping
    public ApiResponse<List<OfficeHourSlotDto>> list(@RequestParam(required = false) Long mentorId) {
        return ApiResponse.ok(officeHourService.listSlots(mentorId));
    }

    @Operation(summary = "Delete an office hour slot owned by the authenticated mentor")
    @DeleteMapping("/{id}")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<Void> delete(@PathVariable Long id, @AuthenticationPrincipal CurrentUser user) {
        officeHourService.deleteSlot(id, user.userId());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "Book a mentor office hour slot (zero credit cost)")
    @PostMapping("/{slotId}/book")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OfficeHourBookingDto> book(
            @PathVariable Long slotId,
            @AuthenticationPrincipal CurrentUser user,
            @RequestBody(required = false) @Valid BookOfficeHourRequest request
    ) {
        return ApiResponse.ok(officeHourService.bookSlot(slotId, user.userId(), request));
    }

    @Operation(summary = "List office hour bookings for the authenticated user")
    @GetMapping("/bookings/me")
    public ApiResponse<List<OfficeHourBookingDto>> myBookings(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(officeHourService.myBookings(user.userId()));
    }
}
