package com.educhain.user.controller;

import com.educhain.user.dto.AvailabilityResponse;
import com.educhain.user.dto.PresignedUrlResponse;
import com.educhain.user.dto.UserInternalSummary;
import com.educhain.user.service.AvailabilityService;
import com.educhain.user.service.FileStorageService;
import com.educhain.user.service.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal service-to-service endpoints protected by {@code InternalAuthFilter} (not exposed via API Gateway).
 */
@RestController
@RequestMapping("/internal/users")
@RequiredArgsConstructor
public class InternalUserController {

    private final ProfileService profileService;
    private final AvailabilityService availabilityService;
    private final FileStorageService fileStorageService;

    @GetMapping("/{id}/summary")
    public UserInternalSummary getSummary(@PathVariable Long id) {
        return profileService.getInternalSummary(id);
    }

    @GetMapping("/{id}/availability")
    public AvailabilityResponse getAvailability(@PathVariable Long id) {
        return availabilityService.getAvailability(id);
    }

    @GetMapping("/blocked-check")
    public boolean isBlocked(@RequestParam Long userA, @RequestParam Long userB) {
        return profileService.isBlocked(userA, userB);
    }

    @GetMapping("/files/{fileId}/url")
    public PresignedUrlResponse getPresignedFileUrl(@PathVariable String fileId) {
        return fileStorageService.getPresignedUrl(fileId);
    }
}
