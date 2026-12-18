package com.educhain.mentorship.repository;

import com.educhain.mentorship.domain.BroadcastRegistrationStatus;
import com.educhain.mentorship.entity.BroadcastRegistration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BroadcastRegistrationRepository extends JpaRepository<BroadcastRegistration, Long> {

    Optional<BroadcastRegistration> findByBroadcastIdAndStudentId(Long broadcastId, Long studentId);

    boolean existsByBroadcastIdAndStudentIdAndStatus(Long broadcastId, Long studentId, BroadcastRegistrationStatus status);

    List<BroadcastRegistration> findByBroadcastIdAndStatusOrderByRegisteredAtAsc(
            Long broadcastId, BroadcastRegistrationStatus status);
}
