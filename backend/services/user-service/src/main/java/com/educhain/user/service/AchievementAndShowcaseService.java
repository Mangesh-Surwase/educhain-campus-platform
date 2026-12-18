package com.educhain.user.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.user.dto.AchievementDto;
import com.educhain.user.dto.CreateAchievementRequest;
import com.educhain.user.dto.PublicProfileResponse;
import com.educhain.user.dto.PublicTranscriptResponse;
import com.educhain.user.dto.ShowcaseResponse;
import com.educhain.user.entity.Department;
import com.educhain.user.entity.PrivacySetting;
import com.educhain.user.entity.Profile;
import com.educhain.user.entity.UserAchievement;
import com.educhain.user.repository.DepartmentRepository;
import com.educhain.user.repository.PrivacySettingRepository;
import com.educhain.user.repository.ProfileRepository;
import com.educhain.user.repository.UserAchievementRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Manages student/mentor achievements, rich public showcase profiles, and shareable public skill transcripts.
 */
@Service
@RequiredArgsConstructor
public class AchievementAndShowcaseService {

    private final UserAchievementRepository achievementRepository;
    private final ProfileRepository profileRepository;
    private final PrivacySettingRepository privacySettingRepository;
    private final DepartmentRepository departmentRepository;
    private final ProfileService profileService;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<AchievementDto> listAchievements(Long userId) {
        return achievementRepository.findByUserIdOrderByAchievedDateDescCreatedAtDesc(userId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public AchievementDto addAchievement(Long userId, CreateAchievementRequest request) {
        if (request.proofFileId() != null && !request.proofFileId().isBlank()) {
            fileStorageService.assertOwnedActiveFile(request.proofFileId().trim(), userId);
        }

        UserAchievement entity = new UserAchievement();
        entity.setUserId(userId);
        entity.setTitle(request.title().trim());
        entity.setCategory(request.category());
        entity.setIssuer(request.issuer() != null ? request.issuer().trim() : null);
        entity.setAchievedDate(request.achievedDate());
        entity.setDescription(request.description() != null ? request.description().trim() : null);
        entity.setProofFileId(request.proofFileId() != null && !request.proofFileId().isBlank()
                ? request.proofFileId().trim()
                : null);

        return toDto(achievementRepository.save(entity));
    }

    @Transactional
    public void deleteAchievement(Long userId, Long achievementId) {
        UserAchievement entity = achievementRepository.findById(achievementId)
                .orElseThrow(() -> BusinessException.notFound("Achievement not found"));
        if (!entity.getUserId().equals(userId)) {
            throw BusinessException.forbidden("You do not own this achievement");
        }
        achievementRepository.delete(entity);
    }

    /**
     * Aggregates privacy-filtered profile, pre-signed avatar URL, and uploaded achievements/certificates.
     */
    @Transactional(readOnly = true)
    public ShowcaseResponse getShowcase(Long viewerUserId, Long targetUserId) {
        PublicProfileResponse publicProfile = profileService.getPublicProfile(viewerUserId, targetUserId);
        String avatarUrl = fileStorageService.resolvePresignedUrlOrNull(publicProfile.avatarFileId());
        List<AchievementDto> achievements = listAchievements(targetUserId);
        return new ShowcaseResponse(publicProfile, avatarUrl, achievements);
    }

    /**
     * Returns a public shareable resume transcript if {@code showTranscript} is enabled in privacy settings.
     */
    @Transactional(readOnly = true)
    public PublicTranscriptResponse getPublicTranscript(String slug) {
        Profile profile = profileRepository.findByTranscriptSlug(slug)
                .orElseThrow(() -> BusinessException.notFound("Public skill transcript not found"));

        PrivacySetting privacy = privacySettingRepository.findById(profile.getUserId()).orElse(null);
        if (privacy != null && !privacy.isShowTranscript()) {
            throw BusinessException.forbidden("This user has disabled public transcript sharing");
        }

        Department dept = profile.getDepartmentId() != null
                ? departmentRepository.findById(profile.getDepartmentId()).orElse(null)
                : null;
        boolean showYear = privacy == null || privacy.isShowYear();

        return new PublicTranscriptResponse(
                profile.getTranscriptSlug(),
                profile.getFullName(),
                dept != null ? dept.getName() : null,
                dept != null ? dept.getCode() : null,
                showYear ? profile.getYearOfStudy() : null,
                showYear ? profile.getDivision() : null,
                profile.getBio(),
                profile.getGithubUrl(),
                profile.getLinkedinUrl(),
                profile.getPortfolioUrl(),
                readListJson(profile.getSkillsKnownSummaryJson()),
                profile.getReliabilityScore(),
                listAchievements(profile.getUserId()),
                Instant.now()
        );
    }

    private AchievementDto toDto(UserAchievement entity) {
        return new AchievementDto(
                entity.getId(),
                entity.getTitle(),
                entity.getCategory(),
                entity.getIssuer(),
                entity.getAchievedDate(),
                entity.getDescription(),
                entity.getProofFileId(),
                fileStorageService.resolvePresignedUrlOrNull(entity.getProofFileId()),
                entity.getCreatedAt()
        );
    }

    private List<String> readListJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }
}
