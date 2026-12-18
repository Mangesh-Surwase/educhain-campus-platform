package com.educhain.mentorship.repository;

import com.educhain.mentorship.entity.Milestone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {

    List<Milestone> findByGoalIdInOrderByCreatedAtAsc(List<Long> goalIds);
}
