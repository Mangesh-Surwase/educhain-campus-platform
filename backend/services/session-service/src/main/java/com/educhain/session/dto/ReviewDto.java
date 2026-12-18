package com.educhain.session.dto;

import com.educhain.session.entity.ReviewStatus;

import java.time.Instant;
import java.util.List;

public record ReviewDto(
        Long id,
        Long sessionId,
        Long reviewerId,
        String reviewerName,
        Long revieweeId,
        String revieweeName,
        String roleOfReviewee,
        int rating,
        String comment,
        List<String> tags,
        boolean isPublic,
        ReviewStatus status,
        Instant editedUntil,
        Instant createdAt,
        Instant updatedAt
) {
}
