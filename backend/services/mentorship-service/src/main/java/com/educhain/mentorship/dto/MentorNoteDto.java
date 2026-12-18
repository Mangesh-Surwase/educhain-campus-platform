package com.educhain.mentorship.dto;

import com.educhain.mentorship.domain.NoteType;
import com.educhain.mentorship.domain.NoteVisibility;

import java.time.Instant;

public record MentorNoteDto(
        Long id,
        Long mentorshipId,
        Long authorId,
        String content,
        NoteVisibility visibility,
        NoteType noteType,
        Instant createdAt
) {
}
