package com.educhain.mentorship.repository;

import com.educhain.mentorship.domain.MentorshipStatus;
import com.educhain.mentorship.entity.Mentorship;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MentorshipRepository extends JpaRepository<Mentorship, Long> {

    long countByMentorIdAndStatus(Long mentorId, MentorshipStatus status);

    boolean existsByMentorIdAndMenteeIdAndStatus(Long mentorId, Long menteeId, MentorshipStatus status);

    List<Mentorship> findByMentorIdOrMenteeIdOrderByStartedAtDesc(Long mentorId, Long menteeId);

    List<Mentorship> findByStatus(MentorshipStatus status);
}
