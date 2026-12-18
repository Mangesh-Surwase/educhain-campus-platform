package com.educhain.user.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.user.dto.AchievementDto;
import com.educhain.user.dto.CreateAchievementRequest;
import com.educhain.user.dto.PublicTranscriptResponse;
import com.educhain.user.dto.ShowcaseResponse;
import com.educhain.user.service.AchievementAndShowcaseService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Achievements, rich senior/peer showcase profile, and public skill transcript endpoints.
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Achievements & Showcase", description = "Showcase profiles, achievements, and public skill transcripts")
public class AchievementAndShowcaseController {

    private final AchievementAndShowcaseService showcaseService;

    @Operation(summary = "List current user's uploaded achievements")
    @GetMapping("/me/achievements")
    public ResponseEntity<ApiResponse<List<AchievementDto>>> listMyAchievements(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(showcaseService.listAchievements(currentUser.userId())));
    }

    @Operation(summary = "Add an achievement, hackathon win, placement, or certificate")
    @PostMapping("/me/achievements")
    public ResponseEntity<ApiResponse<AchievementDto>> addAchievement(
            CurrentUser currentUser,
            @Valid @RequestBody CreateAchievementRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(showcaseService.addAchievement(currentUser.userId(), request)));
    }

    @Operation(summary = "Delete an achievement owned by current user")
    @DeleteMapping("/me/achievements/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteAchievement(CurrentUser currentUser, @PathVariable Long id) {
        showcaseService.deleteAchievement(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }

    @Operation(summary = "List achievements for a given user")
    @GetMapping("/{id}/achievements")
    public ResponseEntity<ApiResponse<List<AchievementDto>>> listUserAchievements(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(showcaseService.listAchievements(id)));
    }

    @Operation(summary = "Fetch full showcase profile (profile + avatar URL + achievements)")
    @GetMapping("/{id}/showcase")
    public ResponseEntity<ApiResponse<ShowcaseResponse>> getShowcase(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.ok(showcaseService.getShowcase(currentUser.userId(), id)));
    }

    @Operation(summary = "Public shareable skill transcript (requires showTranscript privacy toggle enabled)")
    @GetMapping("/public/transcript/{slug}")
    public ResponseEntity<ApiResponse<PublicTranscriptResponse>> getPublicTranscript(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(showcaseService.getPublicTranscript(slug)));
    }
}
