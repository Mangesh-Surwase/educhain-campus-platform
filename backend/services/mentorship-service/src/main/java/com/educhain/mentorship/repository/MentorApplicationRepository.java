package com.educhain.mentorship.repository;

import com.educhain.mentorship.domain.ApplicationStatus;
import com.educhain.mentorship.entity.MentorApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MentorApplicationRepository extends JpaRepository<MentorApplication, Long> {

    Optional<MentorApplication> findTopByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByUserIdAndStatusIn(Long userId, List<ApplicationStatus> statuses);

    List<MentorApplication> findByStatusOrderByCreatedAtAsc(ApplicationStatus status);

    List<MentorApplication> findAllByOrderByCreatedAtDesc();
}
