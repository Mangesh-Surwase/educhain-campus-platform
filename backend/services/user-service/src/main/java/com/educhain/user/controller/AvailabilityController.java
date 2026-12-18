package com.educhain.user.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.user.dto.AvailabilityExceptionDto;
import com.educhain.user.dto.AvailabilityResponse;
import com.educhain.user.dto.AvailabilitySlotDto;
import com.educhain.user.service.AvailabilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Weekly availability and date-exception management endpoints.
 */
@RestController
@RequestMapping("/api/users/me/availability")
@RequiredArgsConstructor
@Tag(name = "Availability", description = "Weekly free slots and date exceptions")
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    @Operation(summary = "Get current user's weekly availability and exceptions")
    @GetMapping
    public ResponseEntity<ApiResponse<AvailabilityResponse>> getMyAvailability(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(availabilityService.getAvailability(currentUser.userId())));
    }

    @Operation(summary = "Replace weekly availability slots (15-min granularity, non-overlapping)")
    @PutMapping
    public ResponseEntity<ApiResponse<AvailabilityResponse>> replaceWeeklySlots(
            CurrentUser currentUser,
            @Valid @RequestBody List<AvailabilitySlotDto> slots
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                availabilityService.replaceWeeklySlots(currentUser.userId(), slots)));
    }

    @Operation(summary = "Add a date-specific BLOCKED or EXTRA availability exception")
    @PostMapping("/exceptions")
    public ResponseEntity<ApiResponse<AvailabilityExceptionDto>> addException(
            CurrentUser currentUser,
            @Valid @RequestBody AvailabilityExceptionDto exception
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(availabilityService.addException(currentUser.userId(), exception)));
    }

    @Operation(summary = "Delete an availability exception owned by the current user")
    @DeleteMapping("/exceptions/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteException(CurrentUser currentUser, @PathVariable Long id) {
        availabilityService.deleteException(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }
}
