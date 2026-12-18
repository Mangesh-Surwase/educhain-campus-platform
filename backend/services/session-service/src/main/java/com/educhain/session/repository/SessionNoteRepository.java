package com.educhain.session.repository;

import com.educhain.session.entity.NoteVisibility;
import com.educhain.session.entity.SessionNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SessionNoteRepository extends JpaRepository<SessionNote, Long> {

    @Query("""
            SELECT n FROM SessionNote n
            WHERE n.sessionId = :sessionId
              AND (n.visibility = :bothVis OR n.authorId = :viewerId)
            ORDER BY n.createdAt ASC
            """)
    List<SessionNote> findVisibleForParticipant(
            @Param("sessionId") Long sessionId,
            @Param("viewerId") Long viewerId,
            @Param("bothVis") NoteVisibility bothVis
    );
}
