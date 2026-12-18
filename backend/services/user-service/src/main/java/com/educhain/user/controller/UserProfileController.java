package com.educhain.user.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.user.dto.BlockedUserDto;
import com.educhain.user.dto.FileUploadResponse;
import com.educhain.user.dto.NotificationPreferenceDto;
import com.educhain.user.dto.OnboardingRequest;
import com.educhain.user.dto.PrivacySettingsDto;
import com.educhain.user.dto.ProfileResponse;
import com.educhain.user.dto.PublicProfileResponse;
import com.educhain.user.dto.UpdateProfileRequest;
import com.educhain.user.service.FileStorageService;
import com.educhain.user.service.PrivacyAndBlockService;
import com.educhain.user.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * User profile, onboarding, privacy, notification preference, and block endpoints (Phase 2A).
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "User Profiles", description = "Campus onboarding, profiles, privacy, and blocking")
public class UserProfileController {

    private final ProfileService profileService;
    private final PrivacyAndBlockService privacyAndBlockService;
    private final FileStorageService fileStorageService;

    @Operation(summary = "Get current authenticated user's profile")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ProfileResponse>> getMyProfile(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.getMyProfile(currentUser)));
    }

    @Operation(summary = "Complete mandatory student/mentor onboarding")
    @PutMapping("/me/onboarding")
    public ResponseEntity<ApiResponse<ProfileResponse>> completeOnboarding(
            CurrentUser currentUser,
            @Valid @RequestBody OnboardingRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.completeOnboarding(currentUser, request)));
    }

    @Operation(summary = "Update current user's profile")
    @PutMapping("/me")
    public ResponseEntity<ApiResponse<ProfileResponse>> updateMyProfile(
            CurrentUser currentUser,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.updateMyProfile(currentUser, request)));
    }

    @Operation(summary = "Upload profile avatar to MinIO and update profile")
    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProfileResponse>> uploadAvatar(
            CurrentUser currentUser,
            @RequestParam("file") MultipartFile file
    ) {
        FileUploadResponse uploaded = fileStorageService.upload(currentUser.userId(), "avatars", file);
        return ResponseEntity.ok(ApiResponse.ok(profileService.attachAvatar(currentUser, uploaded.fileId())));
    }

    @Operation(summary = "View another user's privacy-filtered profile")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PublicProfileResponse>> getPublicProfile(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.getPublicProfile(currentUser.userId(), id)));
    }

    @Operation(summary = "Get current user's privacy settings")
    @GetMapping("/me/privacy")
    public ResponseEntity<ApiResponse<PrivacySettingsDto>> getPrivacy(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(privacyAndBlockService.getPrivacy(currentUser.userId())));
    }

    @Operation(summary = "Update current user's privacy settings")
    @PutMapping("/me/privacy")
    public ResponseEntity<ApiResponse<PrivacySettingsDto>> updatePrivacy(
            CurrentUser currentUser,
            @Valid @RequestBody PrivacySettingsDto dto
    ) {
        return ResponseEntity.ok(ApiResponse.ok(privacyAndBlockService.updatePrivacy(currentUser.userId(), dto)));
    }

    @Operation(summary = "Get current user's notification preferences")
    @GetMapping("/me/notification-preferences")
    public ResponseEntity<ApiResponse<List<NotificationPreferenceDto>>> getNotificationPreferences(
            CurrentUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                privacyAndBlockService.getNotificationPreferences(currentUser.userId())));
    }

    @Operation(summary = "Replace current user's notification preferences")
    @PutMapping("/me/notification-preferences")
    public ResponseEntity<ApiResponse<List<NotificationPreferenceDto>>> updateNotificationPreferences(
            CurrentUser currentUser,
            @Valid @RequestBody List<NotificationPreferenceDto> preferences
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                privacyAndBlockService.replaceNotificationPreferences(currentUser.userId(), preferences)));
    }

    @Operation(summary = "List users blocked by current user")
    @GetMapping("/me/blocks")
    public ResponseEntity<ApiResponse<List<BlockedUserDto>>> listBlocks(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(privacyAndBlockService.listBlockedUsers(currentUser.userId())));
    }

    @Operation(summary = "Block a user")
    @PostMapping("/{id}/block")
    public ResponseEntity<ApiResponse<Void>> blockUser(CurrentUser currentUser, @PathVariable Long id) {
        privacyAndBlockService.blockUser(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }

    @Operation(summary = "Unblock a user")
    @DeleteMapping("/{id}/block")
    public ResponseEntity<ApiResponse<Void>> unblockUser(CurrentUser currentUser, @PathVariable Long id) {
        privacyAndBlockService.unblockUser(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }
}
