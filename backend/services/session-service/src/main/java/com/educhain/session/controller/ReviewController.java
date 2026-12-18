package com.educhain.session.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.session.dto.CreateReviewRequest;
import com.educhain.session.dto.PendingReviewItemDto;
import com.educhain.session.dto.ReviewDto;
import com.educhain.session.dto.UpdateReviewRequest;
import com.educhain.session.dto.UserReviewsPageDto;
import com.educhain.session.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Post-session 5-star reviews, 24h edit window, and peer Bayesian reputation endpoints (Section 12.11).
 */
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR, PortalType.ADMIN})
@Tag(name = "Reviews & Reputation", description = "Post-session ratings, pending queue, and Bayesian scores")
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    @Operation(summary = "Submit a post-session rating and review")
    public ApiResponse<ReviewDto> create(
            CurrentUser user,
            @Valid @RequestBody CreateReviewRequest body
    ) {
        return ApiResponse.ok(reviewService.createReview(user.userId(), body));
    }

    @PutMapping("/{id}")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    @Operation(summary = "Edit caller's review within 24 hours")
    public ApiResponse<ReviewDto> update(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody UpdateReviewRequest body
    ) {
        return ApiResponse.ok(reviewService.updateReview(user.userId(), id, body));
    }

    @GetMapping("/users/{userId}")
    @Operation(summary = "Get a peer's Bayesian reputation aggregate and public reviews")
    public ApiResponse<UserReviewsPageDto> userReviews(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        ReviewService.PagedUserReviewsResult result = reviewService.getUserReviews(userId, page, size);
        return ApiResponse.paged(result.body(), result.meta());
    }

    @GetMapping("/pending")
    @RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
    @Operation(summary = "List finished sessions awaiting caller's review")
    public ApiResponse<List<PendingReviewItemDto>> pending(CurrentUser user) {
        return ApiResponse.ok(reviewService.listPendingReviews(user.userId()));
    }
}
