package com.educhain.mentorship.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.config.MentorshipProperties;
import com.educhain.mentorship.domain.ApplicationStatus;
import com.educhain.mentorship.dto.MentorApplicationDecisionRequest;
import com.educhain.mentorship.dto.MentorApplicationDto;
import com.educhain.mentorship.dto.SubmitMentorApplicationRequest;
import com.educhain.mentorship.entity.MentorApplication;
import com.educhain.mentorship.entity.MentorProfile;
import com.educhain.mentorship.repository.MentorApplicationRepository;
import com.educhain.mentorship.repository.MentorProfileRepository;
import com.educhain.mentorship.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Manages mentor applications, approval/rejection decisions, and initial mentor profile provisioning.
 */
@Service
@RequiredArgsConstructor
public class MentorApplicationService {

    private final MentorApplicationRepository applicationRepository;
    private final MentorProfileRepository profileRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final JsonListCodec jsonListCodec;
    private final UserGatewayPort userGateway;
    private final MentorshipProperties properties;

    /**
     * Submits a new mentor application if the user does not already have a pending or approved application.
     */
    @Transactional
    public MentorApplicationDto submitApplication(Long userId, SubmitMentorApplicationRequest request) {
        if (applicationRepository.existsByUserIdAndStatusIn(
                userId, List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.APPROVED))) {
            throw new BusinessException(ErrorCode.CONFLICT, "An active or approved mentor application already exists");
        }

        Instant now = Instant.now();
        MentorApplication app = new MentorApplication();
        app.setTenantId(properties.getDefaultTenantId());
        app.setUserId(userId);
        app.setType(request.type());
        app.setYearOrDesignation(request.yearOrDesignation().trim());
        app.setExpertiseAreasJson(jsonListCodec.toJson(request.expertiseAreas()));
        app.setAchievements(request.achievements().trim());
        app.setProofFileIdsJson(jsonListCodec.toJson(request.proofFileIds()));
        app.setMotivation(request.motivation().trim());
        app.setStatus(ApplicationStatus.SUBMITTED);
        app.setCreatedAt(now);
        app.setUpdatedAt(now);

        MentorApplication saved = applicationRepository.save(app);

        outboxEventRepository.save(outboxEventFactory.create(
                "MentorApplication",
                String.valueOf(saved.getId()),
                EventTopics.MENTOR_APPLICATION_SUBMITTED,
                "mentorship-service",
                Map.of(
                        "applicationId", saved.getId(),
                        "userId", saved.getUserId(),
                        "type", saved.getType().name()
                )
        ));

        return toDto(saved);
    }

    /**
     * Returns the latest mentor application for the authenticated applicant.
     */
    @Transactional(readOnly = true)
    public MentorApplicationDto getMyApplication(Long userId) {
        MentorApplication app = applicationRepository.findTopByUserIdOrderByCreatedAtDesc(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "No mentor application found"));
        return toDto(app);
    }

    /**
     * Lists mentor applications filtered optionally by status (for admin queue integration).
     */
    @Transactional(readOnly = true)
    public List<MentorApplicationDto> listApplications(ApplicationStatus status) {
        List<MentorApplication> list = status == null
                ? applicationRepository.findAllByOrderByCreatedAtDesc()
                : applicationRepository.findByStatusOrderByCreatedAtAsc(status);
        return list.stream().map(this::toDto).toList();
    }

    /**
     * Approves or rejects a mentor application, provisions {@link MentorProfile} on approval, and emits outbox events.
     */
    @Transactional
    public MentorApplicationDto decideApplication(Long applicationId, Long fallbackReviewerId, MentorApplicationDecisionRequest request) {
        MentorApplication app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Mentor application not found"));

        if (app.getStatus() == ApplicationStatus.APPROVED || app.getStatus() == ApplicationStatus.REJECTED) {
            throw new BusinessException(ErrorCode.CONFLICT, "Mentor application has already been decided");
        }

        Instant now = Instant.now();
        Long reviewerId = request.reviewerId() != null ? request.reviewerId() : fallbackReviewerId;
        app.setReviewedBy(reviewerId);
        app.setReviewNote(request.reviewNote() != null ? request.reviewNote().trim() : null);
        app.setReviewedAt(now);
        app.setUpdatedAt(now);

        List<String> expertise = jsonListCodec.fromJson(app.getExpertiseAreasJson());

        if (Boolean.TRUE.equals(request.approved())) {
            app.setStatus(ApplicationStatus.APPROVED);
            ensureMentorProfile(app, expertise, now);

            outboxEventRepository.save(outboxEventFactory.create(
                    "MentorApplication",
                    String.valueOf(app.getId()),
                    EventTopics.MENTOR_APPLICATION_APPROVED,
                    "mentorship-service",
                    new DomainPayloads.MentorApplicationApprovedPayload(app.getId(), app.getUserId(), expertise)
            ));
        } else {
            app.setStatus(ApplicationStatus.REJECTED);
            outboxEventRepository.save(outboxEventFactory.create(
                    "MentorApplication",
                    String.valueOf(app.getId()),
                    EventTopics.MENTOR_APPLICATION_REJECTED,
                    "mentorship-service",
                    Map.of(
                            "applicationId", app.getId(),
                            "userId", app.getUserId(),
                            "reviewNote", app.getReviewNote() != null ? app.getReviewNote() : ""
                    )
            ));
        }

        return toDto(applicationRepository.save(app));
    }

    private void ensureMentorProfile(MentorApplication app, List<String> expertise, Instant now) {
        if (profileRepository.existsById(app.getUserId())) {
            return;
        }
        MentorProfile profile = new MentorProfile();
        profile.setUserId(app.getUserId());
        profile.setTenantId(app.getTenantId());
        profile.setHeadline(app.getYearOrDesignation() + " • Campus Mentor");
        profile.setExpertiseAreasJson(jsonListCodec.toJson(expertise));
        profile.setLanguagesJson("[\"English\"]");
        profile.setMaxActiveMentees(properties.getDefaultMaxActiveMentees());
        profile.setAcceptingMentees(true);
        profile.setMentorPoints(0);
        profile.setTotalHours(BigDecimal.ZERO);
        profile.setRating(BigDecimal.ZERO);
        profile.setVerificationsCompleted(0);
        profile.setBroadcastsHosted(0);
        profile.setCreatedAt(now);
        profile.setUpdatedAt(now);
        profileRepository.save(profile);
    }

    private MentorApplicationDto toDto(MentorApplication app) {
        String applicantName = userGateway.getUserSummary(app.getUserId())
                .map(UserGatewayPort.UserSummary::fullName)
                .orElse("Campus Applicant");
        return new MentorApplicationDto(
                app.getId(),
                app.getUserId(),
                applicantName,
                app.getType(),
                app.getYearOrDesignation(),
                jsonListCodec.fromJson(app.getExpertiseAreasJson()),
                app.getAchievements(),
                jsonListCodec.fromJson(app.getProofFileIdsJson()),
                app.getMotivation(),
                app.getStatus(),
                app.getReviewedBy(),
                app.getReviewNote(),
                app.getReviewedAt(),
                app.getCreatedAt(),
                app.getUpdatedAt()
        );
    }
}
