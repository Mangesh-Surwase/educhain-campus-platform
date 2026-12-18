package com.educhain.credit.dto;

import com.educhain.credit.entity.RewardCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SaveRewardCatalogRequest(
        @NotBlank @Size(min = 3, max = 160) String title,
        @NotBlank @Size(min = 5, max = 500) String description,
        @NotNull RewardCategory category,
        @NotNull @DecimalMin("1.00") BigDecimal creditCost,
        @NotNull @Min(0) Integer stockRemaining,
        Boolean active
) {
}
