package com.educhain.mentorship.repository;

import com.educhain.mentorship.entity.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface CheckInRepository extends JpaRepository<CheckIn, Long> {

    List<CheckIn> findByMentorshipIdOrderByWeekNoDescCreatedAtDesc(Long mentorshipId);

    boolean existsByMentorshipIdAndCreatedAtAfter(Long mentorshipId, Instant after);
}
