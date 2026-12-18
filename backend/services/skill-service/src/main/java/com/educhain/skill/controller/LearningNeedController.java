package com.educhain.skill.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.skill.dto.CreateLearningNeedRequest;
import com.educhain.skill.dto.LearningNeedDto;
import com.educhain.skill.dto.UpdateNeedStatusRequest;
import com.educhain.skill.entity.BountyStatus;
import com.educhain.skill.entity.NeedStatus;
import com.educhain.skill.service.LearningNeedService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Learning needs and urgent skill bounty board endpoints.
 */
@RestController
@RequestMapping("/api/skills/needs")
@RequiredArgsConstructor
@Tag(name = "Learning Needs & Bounties", description = "Student learning needs and urgent skill bounty board")
public class LearningNeedController {

    private final LearningNeedService needService;

    @Operation(summary = "List campus learning needs and urgent skill bounties")
    @GetMapping
    public ResponseEntity<ApiResponse<List<LearningNeedDto>>> listNeeds(
            @RequestParam(required = false) Long skillId,
            @RequestParam(required = false) NeedStatus status,
            @RequestParam(required = false) BountyStatus bountyStatus,
            @RequestParam(defaultValue = "false") boolean onlyBounties
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                needService.listNeeds(skillId, status, bountyStatus, onlyBounties)));
    }

    @Operation(summary = "List learning needs posted by the caller")
    @GetMapping("/me")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<List<LearningNeedDto>>> listMyNeeds(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(needService.listMyNeeds(currentUser.userId())));
    }

    @Operation(summary = "Post a learning need or open an urgent skill bounty")
    @PostMapping
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<LearningNeedDto>> createNeed(
            CurrentUser currentUser,
            @Valid @RequestBody CreateLearningNeedRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(needService.createNeed(currentUser.userId(), request)));
    }

    @Operation(summary = "Update status of a learning need owned by the caller")
    @PatchMapping("/{id}/status")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<LearningNeedDto>> updateStatus(
            CurrentUser currentUser,
            @PathVariable Long id,
            @Valid @RequestBody UpdateNeedStatusRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                needService.updateNeedStatus(currentUser.userId(), id, request.status())));
    }

    @Operation(summary = "Delete a learning need owned by the caller")
    @DeleteMapping("/{id}")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<Void>> deleteNeed(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        needService.deleteNeed(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }
}
