package com.educhain.session.repository;

import com.educhain.session.entity.SessionSafetyIncident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SessionSafetyIncidentRepository extends JpaRepository<SessionSafetyIncident, Long> {

    List<SessionSafetyIncident> findBySessionIdOrderByCreatedAtDesc(Long sessionId);
}
