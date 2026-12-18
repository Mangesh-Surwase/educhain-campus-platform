package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.NoteType;
import com.educhain.mentorship.domain.NoteVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateMentorNoteRequest(
        @NotBlank @Size(max = 5000) String content,
        NoteVisibility visibility,
        NoteType noteType
) {
}
