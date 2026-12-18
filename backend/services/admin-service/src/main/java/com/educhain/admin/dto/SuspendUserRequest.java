package com.educhain.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SuspendUserRequest(
        @Min(1) @Max(365) Integer days,
        @NotBlank @Size(min = 5, max = 1000) String reason
) {
}
