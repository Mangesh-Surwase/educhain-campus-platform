package com.educhain.mentorship.repository;

import com.educhain.mentorship.entity.Goal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GoalRepository extends JpaRepository<Goal, Long> {

    List<Goal> findByMentorshipIdOrderByCreatedAtAsc(Long mentorshipId);

    long countByMentorshipId(Long mentorshipId);
}
