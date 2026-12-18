package com.educhain.mentorship.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "check_ins")
@Getter
@Setter
@NoArgsConstructor
public class CheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mentorship_id", nullable = false)
    private Long mentorshipId;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Column(name = "week_no", nullable = false)
    private int weekNo;

    @Column(nullable = false)
    private int mood;

    @Column(name = "progress_text", nullable = false, length = 2000)
    private String progressText;

    @Column(length = 1000)
    private String blockers;

    @Column(name = "mentor_feedback", length = 1500)
    private String mentorFeedback;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
