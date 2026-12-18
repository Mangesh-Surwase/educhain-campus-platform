package com.educhain.mentorship.repository;

import com.educhain.mentorship.entity.MentorNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MentorNoteRepository extends JpaRepository<MentorNote, Long> {

    List<MentorNote> findByMentorshipIdOrderByCreatedAtDesc(Long mentorshipId);
}
