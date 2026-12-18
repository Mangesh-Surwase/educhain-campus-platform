package com.educhain.mentorship.repository;

import com.educhain.mentorship.entity.ActionItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ActionItemRepository extends JpaRepository<ActionItem, Long> {

    List<ActionItem> findByMentorshipIdOrderByCreatedAtDesc(Long mentorshipId);
}
