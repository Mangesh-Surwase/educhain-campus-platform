package com.educhain.session.dto;

import com.educhain.session.entity.NoteVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SessionNoteRequest(
        @NotBlank(message = "Note content is required")
        @Size(max = 2000, message = "Note must not exceed 2000 characters")
        String content,

        NoteVisibility visibility
) {
}
