package com.educhain.session.repository;

import com.educhain.session.entity.SessionParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SessionParticipantRepository extends JpaRepository<SessionParticipant, Long> {

    List<SessionParticipant> findBySessionIdOrderByIdAsc(Long sessionId);

    Optional<SessionParticipant> findBySessionIdAndUserId(Long sessionId, Long userId);
}
