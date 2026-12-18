package com.educhain.skill.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.skill.dto.SaveSkillOfferRequest;
import com.educhain.skill.dto.SkillOfferDto;
import com.educhain.skill.dto.UpdateOfferStatusRequest;
import com.educhain.skill.service.SkillOfferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Skill offer creation, editing, pause/resume, and owner listing endpoints.
 */
@RestController
@RequestMapping("/api/skills/offers")
@RequiredArgsConstructor
@Tag(name = "Skill Offers", description = "Manage teaching skill offerings")
public class SkillOfferController {

    private final SkillOfferService offerService;

    @Operation(summary = "List current user's non-deleted skill offers")
    @GetMapping("/me")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<List<SkillOfferDto>>> listMyOffers(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(offerService.listMyOffers(currentUser.userId())));
    }

    @Operation(summary = "Create a new skill offer (requires completed onboarding, max 10 active)")
    @PostMapping
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<SkillOfferDto>> createOffer(
            CurrentUser currentUser,
            @Valid @RequestBody SaveSkillOfferRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(offerService.createOffer(currentUser.userId(), request)));
    }

    @Operation(summary = "Update an existing skill offer owned by the caller")
    @PutMapping("/{id}")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<SkillOfferDto>> updateOffer(
            CurrentUser currentUser,
            @PathVariable Long id,
            @Valid @RequestBody SaveSkillOfferRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(offerService.updateOffer(currentUser.userId(), id, request)));
    }

    @Operation(summary = "Pause or resume a skill offer owned by the caller")
    @PatchMapping("/{id}/status")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<SkillOfferDto>> updateStatus(
            CurrentUser currentUser,
            @PathVariable Long id,
            @Valid @RequestBody UpdateOfferStatusRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                offerService.updateOfferStatus(currentUser.userId(), id, request.status())));
    }

    @Operation(summary = "Soft-delete a skill offer owned by the caller")
    @DeleteMapping("/{id}")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<Void>> deleteOffer(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        offerService.deleteOffer(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }
}
