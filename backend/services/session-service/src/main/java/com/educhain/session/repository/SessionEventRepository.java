package com.educhain.session.repository;

import com.educhain.session.entity.SessionEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SessionEventRepository extends JpaRepository<SessionEvent, Long> {

    List<SessionEvent> findBySessionIdOrderByCreatedAtAsc(Long sessionId);
}
