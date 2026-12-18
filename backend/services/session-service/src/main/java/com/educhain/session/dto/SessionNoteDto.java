package com.educhain.session.dto;

import com.educhain.session.entity.NoteVisibility;

import java.time.Instant;

public record SessionNoteDto(
        Long id,
        Long sessionId,
        Long authorId,
        String authorName,
        String content,
        NoteVisibility visibility,
        Instant createdAt,
        Instant updatedAt
) {
}
