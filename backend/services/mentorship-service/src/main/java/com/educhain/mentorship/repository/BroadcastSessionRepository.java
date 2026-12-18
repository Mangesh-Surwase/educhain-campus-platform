package com.educhain.mentorship.repository;

import com.educhain.mentorship.domain.BroadcastStatus;
import com.educhain.mentorship.entity.BroadcastSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BroadcastSessionRepository extends JpaRepository<BroadcastSession, Long> {

    List<BroadcastSession> findAllByOrderByScheduledStartAsc();

    List<BroadcastSession> findByStatusOrderByScheduledStartAsc(BroadcastStatus status);
}
