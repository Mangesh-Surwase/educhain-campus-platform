package com.educhain.mentorship.repository;

import com.educhain.mentorship.domain.MentorshipRequestStatus;
import com.educhain.mentorship.entity.MentorshipRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MentorshipRequestRepository extends JpaRepository<MentorshipRequest, Long> {

    List<MentorshipRequest> findByMentorIdOrderByCreatedAtDesc(Long mentorId);

    List<MentorshipRequest> findByMenteeIdOrderByCreatedAtDesc(Long menteeId);

    boolean existsByMentorIdAndMenteeIdAndStatus(Long mentorId, Long menteeId, MentorshipRequestStatus status);
}
