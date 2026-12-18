package com.educhain.mentorship.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.mentorship.dto.MentorImpactDto;
import com.educhain.mentorship.dto.MentorProfileDto;
import com.educhain.mentorship.dto.UpdateMentorProfileRequest;
import com.educhain.mentorship.service.MentorProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Mentor Directory & Profiles", description = "Browse approved mentors, update mentor profile, and view impact stats")
@RestController
@RequestMapping("/api/mentorship/mentors")
@RequiredArgsConstructor
public class MentorDirectoryController {

    private final MentorProfileService profileService;

    @Operation(summary = "Browse approved mentors with optional filters")
    @GetMapping
    public ApiResponse<List<MentorProfileDto>> browse(
            @RequestParam(required = false) String expertise,
            @RequestParam(required = false) Boolean acceptingMentees,
            @RequestParam(required = false) BigDecimal minRating,
            @RequestParam(required = false) String q
    ) {
        return ApiResponse.ok(profileService.browseMentors(expertise, acceptingMentees, minRating, q));
    }

    @Operation(summary = "Get an approved mentor's public profile")
    @GetMapping("/{id}")
    public ApiResponse<MentorProfileDto> getById(@PathVariable Long id) {
        return ApiResponse.ok(profileService.getMentor(id));
    }

    @Operation(summary = "Update the authenticated mentor's profile")
    @PutMapping("/me/profile")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<MentorProfileDto> updateMyProfile(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody UpdateMentorProfileRequest request
    ) {
        return ApiResponse.ok(profileService.updateMyProfile(user.userId(), request));
    }

    @Operation(summary = "Get impact stats for the authenticated mentor")
    @GetMapping("/me/impact")
    @RequirePortal(PortalType.MENTOR)
    @PreAuthorize("hasRole('MENTOR')")
    public ApiResponse<MentorImpactDto> myImpact(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(profileService.getMyImpact(user.userId()));
    }
}
