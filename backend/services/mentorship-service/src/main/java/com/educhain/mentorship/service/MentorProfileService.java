package com.educhain.mentorship.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.domain.MentorshipStatus;
import com.educhain.mentorship.dto.MentorImpactDto;
import com.educhain.mentorship.dto.MentorProfileDto;
import com.educhain.mentorship.dto.UpdateMentorProfileRequest;
import com.educhain.mentorship.entity.MentorProfile;
import com.educhain.mentorship.repository.MentorProfileRepository;
import com.educhain.mentorship.repository.MentorshipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Manages approved mentor profiles, directory discovery, and mentor impact metrics.
 */
@Service
@RequiredArgsConstructor
public class MentorProfileService {

    private final MentorProfileRepository profileRepository;
    private final MentorshipRepository mentorshipRepository;
    private final JsonListCodec jsonListCodec;
    private final UserGatewayPort userGateway;

    /**
     * Browses approved mentors filtered by expertise tag, accepting status, minimum rating, and search query.
     */
    @Transactional(readOnly = true)
    public List<MentorProfileDto> browseMentors(String expertise, Boolean acceptingMentees, BigDecimal minRating, String q) {
        BigDecimal ratingFloor = minRating != null ? minRating : BigDecimal.ZERO;
        List<MentorProfile> profiles = Boolean.TRUE.equals(acceptingMentees)
                ? profileRepository.findByAcceptingMenteesTrueAndRatingGreaterThanEqualOrderByRatingDescMentorPointsDesc(ratingFloor)
                : profileRepository.findByRatingGreaterThanEqualOrderByRatingDescMentorPointsDesc(ratingFloor);

        String expertiseFilter = expertise == null ? "" : expertise.trim().toLowerCase(Locale.ROOT);
        String queryFilter = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);

        return profiles.stream()
                .map(this::toDto)
                .filter(dto -> expertiseFilter.isEmpty() || dto.expertiseAreas().stream()
                        .anyMatch(tag -> tag.toLowerCase(Locale.ROOT).contains(expertiseFilter)))
                .filter(dto -> queryFilter.isEmpty()
                        || dto.fullName().toLowerCase(Locale.ROOT).contains(queryFilter)
                        || dto.headline().toLowerCase(Locale.ROOT).contains(queryFilter)
                        || dto.expertiseAreas().stream().anyMatch(tag -> tag.toLowerCase(Locale.ROOT).contains(queryFilter)))
                .toList();
    }

    /**
     * Returns an approved mentor's public profile by user ID.
     */
    @Transactional(readOnly = true)
    public MentorProfileDto getMentor(Long mentorId) {
        MentorProfile profile = profileRepository.findById(mentorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MENTOR_NOT_APPROVED, "Mentor profile not found or not approved"));
        return toDto(profile);
    }

    /**
     * Updates the authenticated mentor's profile settings.
     */
    @Transactional
    public MentorProfileDto updateMyProfile(Long userId, UpdateMentorProfileRequest request) {
        MentorProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MENTOR_NOT_APPROVED, "Approved mentor profile required"));

        profile.setHeadline(request.headline().trim());
        profile.setExpertiseAreasJson(jsonListCodec.toJson(request.expertiseAreas()));
        profile.setMentoringStyle(request.mentoringStyle() != null ? request.mentoringStyle().trim() : null);
        profile.setLanguagesJson(jsonListCodec.toJson(request.languages()));
        profile.setMaxActiveMentees(request.maxActiveMentees());
        profile.setAcceptingMentees(request.acceptingMentees());
        profile.setUpdatedAt(Instant.now());

        return toDto(profileRepository.save(profile));
    }

    /**
     * Returns impact statistics for the authenticated mentor.
     */
    @Transactional(readOnly = true)
    public MentorImpactDto getMyImpact(Long userId) {
        MentorProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MENTOR_NOT_APPROVED, "Approved mentor profile required"));
        long activeCount = mentorshipRepository.countByMentorIdAndStatus(userId, MentorshipStatus.ACTIVE);
        long completedCount = mentorshipRepository.countByMentorIdAndStatus(userId, MentorshipStatus.COMPLETED);
        return new MentorImpactDto(
                profile.getUserId(),
                profile.getMentorPoints(),
                profile.getTotalHours(),
                profile.getRating(),
                activeCount,
                profile.getMaxActiveMentees(),
                completedCount,
                profile.getVerificationsCompleted(),
                profile.getBroadcastsHosted()
        );
    }

    private MentorProfileDto toDto(MentorProfile profile) {
        UserGatewayPort.UserSummary user = userGateway.getUserSummary(profile.getUserId()).orElse(null);
        long activeCount = mentorshipRepository.countByMentorIdAndStatus(profile.getUserId(), MentorshipStatus.ACTIVE);
        return new MentorProfileDto(
                profile.getUserId(),
                user != null && user.fullName() != null ? user.fullName() : "Senior Mentor",
                user != null ? user.departmentCode() : null,
                user != null ? user.yearOfStudy() : null,
                user != null ? user.avatarUrl() : null,
                profile.getHeadline(),
                jsonListCodec.fromJson(profile.getExpertiseAreasJson()),
                profile.getMentoringStyle(),
                jsonListCodec.fromJson(profile.getLanguagesJson()),
                profile.getMaxActiveMentees(),
                activeCount,
                profile.isAcceptingMentees(),
                profile.getMentorPoints(),
                profile.getTotalHours(),
                profile.getRating(),
                profile.getVerificationsCompleted(),
                profile.getBroadcastsHosted(),
                profile.getUpdatedAt()
        );
    }
}
