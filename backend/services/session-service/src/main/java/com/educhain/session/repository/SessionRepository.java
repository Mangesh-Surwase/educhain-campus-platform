package com.educhain.session.repository;

import com.educhain.session.entity.Session;
import com.educhain.session.entity.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SessionRepository extends JpaRepository<Session, Long> {

    Optional<Session> findByBookingId(Long bookingId);

    List<Session> findByStatusAndScheduledStartBefore(SessionStatus status, Instant cutoff);

    List<Session> findByStatusAndScheduledEndBefore(SessionStatus status, Instant cutoff);

    @Query("""
            SELECT DISTINCT s FROM Session s
            LEFT JOIN SessionParticipant p ON p.sessionId = s.id
            WHERE (s.teacherId = :userId OR s.learnerId = :userId OR p.userId = :userId)
              AND (:statuses IS NULL OR s.status IN :statuses)
            ORDER BY s.scheduledStart DESC
            """)
    List<Session> findForParticipant(
            @Param("userId") Long userId,
            @Param("statuses") Collection<SessionStatus> statuses
    );

    @Query("""
            SELECT DISTINCT s FROM Session s
            LEFT JOIN SessionParticipant p ON p.sessionId = s.id
            WHERE (s.teacherId = :userId OR s.learnerId = :userId OR p.userId = :userId)
              AND s.status IN :statuses
            """)
    List<Session> findActiveForUser(
            @Param("userId") Long userId,
            @Param("statuses") Collection<SessionStatus> statuses
    );
}
