package com.educhain.skill.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.skill.dto.AddOfferMediaRequest;
import com.educhain.skill.dto.AddSkillProofRequest;
import com.educhain.skill.dto.CreateOfferCommentRequest;
import com.educhain.skill.dto.SkillCardDto;
import com.educhain.skill.dto.SkillCommentDto;
import com.educhain.skill.dto.SkillMediaDto;
import com.educhain.skill.dto.SkillProofDto;
import com.educhain.skill.service.SkillSocialService;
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
import java.util.Map;

/**
 * MinIO skill media, likes, threaded comments, bookmarks, and proofs endpoints.
 */
@RestController
@RequestMapping("/api/skills")
@RequiredArgsConstructor
@Tag(name = "Skill Social & Media", description = "Media attachments, likes, comments, bookmarks, and proofs")
public class SkillSocialController {

    private final SkillSocialService socialService;

    @Operation(summary = "Attach a MinIO file uploaded to skill-media to an offer")
    @PostMapping("/offers/{id}/media")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<SkillMediaDto>> addMedia(
            CurrentUser currentUser,
            @PathVariable Long id,
            @Valid @RequestBody AddOfferMediaRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(socialService.addMedia(currentUser.userId(), id, request)));
    }

    @Operation(summary = "Remove a media attachment from a skill offer")
    @DeleteMapping("/offers/{id}/media/{mediaId}")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<Void>> deleteMedia(
            CurrentUser currentUser,
            @PathVariable Long id,
            @PathVariable Long mediaId
    ) {
        socialService.deleteMedia(currentUser.userId(), id, mediaId);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }

    @Operation(summary = "Like a skill offer")
    @PostMapping("/offers/{id}/like")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> likeOffer(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        int likesCount = socialService.likeOffer(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("likesCount", likesCount)));
    }

    @Operation(summary = "Remove like from a skill offer")
    @DeleteMapping("/offers/{id}/like")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> unlikeOffer(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        int likesCount = socialService.unlikeOffer(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("likesCount", likesCount)));
    }

    @Operation(summary = "List visible comments on a skill offer")
    @GetMapping("/offers/{id}/comments")
    public ResponseEntity<ApiResponse<List<SkillCommentDto>>> listComments(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(socialService.listComments(id)));
    }

    @Operation(summary = "Add a comment or reply on a skill offer")
    @PostMapping("/offers/{id}/comments")
    public ResponseEntity<ApiResponse<SkillCommentDto>> addComment(
            CurrentUser currentUser,
            @PathVariable Long id,
            @Valid @RequestBody CreateOfferCommentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(socialService.addComment(currentUser.userId(), id, request)));
    }

    @Operation(summary = "Delete/hide a comment (author, offer owner, or admin)")
    @DeleteMapping("/offers/{id}/comments/{commentId}")
    public ResponseEntity<ApiResponse<Void>> deleteComment(
            CurrentUser currentUser,
            @PathVariable Long id,
            @PathVariable Long commentId
    ) {
        boolean isAdmin = "admin".equalsIgnoreCase(currentUser.portal());
        socialService.deleteComment(currentUser.userId(), isAdmin, id, commentId);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }

    @Operation(summary = "Bookmark a skill offer")
    @PostMapping("/offers/{id}/bookmark")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<Void>> bookmarkOffer(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        socialService.bookmarkOffer(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }

    @Operation(summary = "Remove bookmark from a skill offer")
    @DeleteMapping("/offers/{id}/bookmark")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<Void>> removeBookmark(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        socialService.removeBookmark(currentUser.userId(), id);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }

    @Operation(summary = "List current user's bookmarked skill offers")
    @GetMapping("/bookmarks")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<List<SkillCardDto>>> listBookmarks(CurrentUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(socialService.listMyBookmarks(currentUser.userId())));
    }

    @Operation(summary = "Attach a proof link/file/certificate to a skill offer")
    @PostMapping("/offers/{id}/proofs")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<SkillProofDto>> addProof(
            CurrentUser currentUser,
            @PathVariable Long id,
            @Valid @RequestBody AddSkillProofRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(socialService.addProof(currentUser.userId(), id, request)));
    }

    @Operation(summary = "Delete a proof attachment from a skill offer")
    @DeleteMapping("/offers/{id}/proofs/{proofId}")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    public ResponseEntity<ApiResponse<Void>> deleteProof(
            CurrentUser currentUser,
            @PathVariable Long id,
            @PathVariable Long proofId
    ) {
        socialService.deleteProof(currentUser.userId(), id, proofId);
        return ResponseEntity.ok(ApiResponse.okMessage());
    }
}
