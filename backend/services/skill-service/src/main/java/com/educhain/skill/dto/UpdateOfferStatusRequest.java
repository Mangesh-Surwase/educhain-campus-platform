package com.educhain.skill.dto;

import com.educhain.skill.entity.OfferStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateOfferStatusRequest(
        @NotNull(message = "Offer status is required")
        OfferStatus status
) {
}
