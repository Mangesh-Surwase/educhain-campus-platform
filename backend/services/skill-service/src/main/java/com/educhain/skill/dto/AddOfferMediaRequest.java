package com.educhain.skill.dto;

import com.educhain.skill.entity.MediaType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddOfferMediaRequest(
        @NotBlank(message = "fileId is required")
        @Size(max = 36)
        String fileId,

        @NotNull(message = "mediaType is required")
        MediaType mediaType,

        @Size(max = 200)
        String caption,

        @Min(0)
        @Max(20)
        int sortOrder
) {
}
