package com.educhain.mentorship.entity;

import com.educhain.mentorship.domain.ApplicationStatus;
import com.educhain.mentorship.domain.MentorType;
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
@Table(name = "mentor_applications")
@Getter
@Setter
@NoArgsConstructor
public class MentorApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 1L;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MentorType type;

    @Column(name = "year_or_designation", nullable = false, length = 120)
    private String yearOrDesignation;

    @Column(name = "expertise_areas_json", nullable = false, columnDefinition = "TEXT")
    private String expertiseAreasJson;

    @Column(nullable = false, length = 2000)
    private String achievements;

    @Column(name = "proof_file_ids_json", columnDefinition = "TEXT")
    private String proofFileIdsJson;

    @Column(nullable = false, length = 2000)
    private String motivation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ApplicationStatus status = ApplicationStatus.SUBMITTED;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "review_note", length = 1000)
    private String reviewNote;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
