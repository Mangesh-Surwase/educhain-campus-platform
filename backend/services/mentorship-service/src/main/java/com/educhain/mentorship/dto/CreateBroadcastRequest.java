package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.BroadcastCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateBroadcastRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull BroadcastCategory topicCategory,
        @Size(max = 100) String companyOrTag,
        @NotBlank @Size(max = 2000) String description,
        @NotNull Instant scheduledStart,
        @NotNull @Min(15) @Max(240) Integer durationMinutes,
        @NotNull @Min(5) @Max(500) Integer maxCapacity
) {
}
