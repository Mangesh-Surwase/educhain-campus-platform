package com.educhain.mentorship.entity;

import com.educhain.mentorship.domain.VerificationTaskOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "verification_tasks")
@Getter
@Setter
@NoArgsConstructor
public class VerificationTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_id", nullable = false)
    private Long verificationId;

    @Column(name = "mentor_id", nullable = false)
    private Long mentorId;

    @Column(name = "task_description", nullable = false, length = 1500)
    private String taskDescription;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "submission_url", length = 500)
    private String submissionUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private VerificationTaskOutcome outcome = VerificationTaskOutcome.ASSIGNED;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
