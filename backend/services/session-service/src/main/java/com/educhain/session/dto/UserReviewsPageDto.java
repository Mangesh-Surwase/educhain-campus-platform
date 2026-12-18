package com.educhain.session.dto;

import java.util.List;

public record UserReviewsPageDto(
        ReputationSummaryDto reputation,
        List<ReviewDto> reviews
) {
}
