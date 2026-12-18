package com.educhain.user.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.user.dto.OnboardingRequest;
import com.educhain.user.dto.ProfileResponse;
import com.educhain.user.dto.PublicProfileResponse;
import com.educhain.user.dto.UpdateProfileRequest;
import com.educhain.user.dto.UserInternalSummary;
import com.educhain.user.entity.Department;
import com.educhain.user.entity.NotificationPreference;
import com.educhain.user.entity.PrivacySetting;
import com.educhain.user.entity.Profile;
import com.educhain.user.repository.BlockedUserRepository;
import com.educhain.user.repository.DepartmentRepository;
import com.educhain.user.repository.NotificationPreferenceRepository;
import com.educhain.user.repository.OutboxEventRepository;
import com.educhain.user.repository.PrivacySettingRepository;
import com.educhain.user.repository.ProfileRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manages campus profiles, onboarding completion, completeness scoring, and privacy-filtered public views.
 */
@Service
@RequiredArgsConstructor
public class ProfileService {

    private static final List<String> DEFAULT_EVENT_GROUPS = List.of("EXCHANGE", "SESSION", "CREDIT", "MENTORSHIP", "SAFETY");
    private static final List<String> DEFAULT_CHANNELS = List.of("IN_APP", "EMAIL");

    private final ProfileRepository profileRepository;
    private final DepartmentRepository departmentRepository;
    private final PrivacySettingRepository privacySettingRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final ObjectMapper objectMapper;

    /**
     * Returns the current user's profile, creating a base row on demand if the async event has not yet arrived.
     */
    @Transactional
    public ProfileResponse getMyProfile(CurrentUser currentUser) {
        Profile profile = getOrCreateBaseProfile(currentUser);
        return toProfileResponse(profile);
    }

    /**
     * Completes mandatory student/mentor onboarding fields (PRN, dept, year, division, bio, skills summary).
     */
    @Transactional
    public ProfileResponse completeOnboarding(CurrentUser currentUser, OnboardingRequest request) {
        Long tenantId = TenantContext.getTenantId();
        validateDepartment(tenantId, request.departmentId());

        String normalizedPrn = request.prnNumber().trim().toUpperCase();
        if (profileRepository.existsByTenantIdAndPrnNumberIgnoreCaseAndUserIdNot(
                tenantId, normalizedPrn, currentUser.userId())) {
            throw BusinessException.conflict("PRN / Roll number is already linked to another student profile");
        }

        Profile profile = getOrCreateBaseProfile(currentUser);
        profile.setFullName(request.fullName().trim());
        profile.setDisplayName(trimOrNull(request.displayName()));
        profile.setPrnNumber(normalizedPrn);
        profile.setDepartmentId(request.departmentId());
        profile.setYearOfStudy(request.yearOfStudy());
        profile.setDivision(request.division().trim().toUpperCase());
        profile.setBio(request.bio().trim());
        profile.setSkillsKnownSummaryJson(writeListJson(request.skillsKnownSummary()));
        profile.setSkillsWantedSummaryJson(writeListJson(request.skillsWantedSummary()));
        if (request.languages() != null) {
            profile.setLanguagesJson(writeListJson(request.languages()));
        }
        profile.setLinkedinUrl(trimOrNull(request.linkedinUrl()));
        profile.setGithubUrl(trimOrNull(request.githubUrl()));
        profile.setPortfolioUrl(trimOrNull(request.portfolioUrl()));
        profile.setOnboardingCompleted(true);
        profile.setProfileCompleteness(calculateCompleteness(profile));

        Profile saved = profileRepository.save(profile);
        emitProfileUpdated(saved);
        return toProfileResponse(saved);
    }

    /**
     * Updates editable profile attributes and recalculates completeness score.
     */
    @Transactional
    public ProfileResponse updateMyProfile(CurrentUser currentUser, UpdateProfileRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (request.departmentId() != null) {
            validateDepartment(tenantId, request.departmentId());
        }

        Profile profile = getOrCreateBaseProfile(currentUser);
        profile.setFullName(request.fullName().trim());
        profile.setDisplayName(trimOrNull(request.displayName()));
        if (request.departmentId() != null) {
            profile.setDepartmentId(request.departmentId());
        }
        if (request.yearOfStudy() != null) {
            profile.setYearOfStudy(request.yearOfStudy());
        }
        if (request.division() != null) {
            profile.setDivision(trimOrNull(request.division().toUpperCase()));
        }
        if (request.bio() != null) {
            profile.setBio(trimOrNull(request.bio()));
        }
        profile.setLinkedinUrl(trimOrNull(request.linkedinUrl()));
        profile.setGithubUrl(trimOrNull(request.githubUrl()));
        profile.setPortfolioUrl(trimOrNull(request.portfolioUrl()));
        if (request.skillsKnownSummary() != null) {
            profile.setSkillsKnownSummaryJson(writeListJson(request.skillsKnownSummary()));
        }
        if (request.skillsWantedSummary() != null) {
            profile.setSkillsWantedSummaryJson(writeListJson(request.skillsWantedSummary()));
        }
        if (request.languages() != null) {
            profile.setLanguagesJson(writeListJson(request.languages()));
        }
        if (request.timezone() != null && !request.timezone().isBlank()) {
            profile.setTimezone(request.timezone().trim());
        }
        profile.setProfileCompleteness(calculateCompleteness(profile));

        Profile saved = profileRepository.save(profile);
        emitProfileUpdated(saved);
        return toProfileResponse(saved);
    }

    /**
     * Attaches a freshly uploaded MinIO avatar file ID to the current user's profile.
     */
    @Transactional
    public ProfileResponse attachAvatar(CurrentUser currentUser, String avatarFileId) {
        Profile profile = getOrCreateBaseProfile(currentUser);
        profile.setAvatarFileId(avatarFileId);
        profile.setProfileCompleteness(calculateCompleteness(profile));
        Profile saved = profileRepository.save(profile);
        emitProfileUpdated(saved);
        return toProfileResponse(saved);
    }

    /**
     * Internal summary consumed by downstream microservices over {@code /internal/users/**}.
     */
    @Transactional(readOnly = true)
    public UserInternalSummary getInternalSummary(Long userId) {
        Profile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> BusinessException.notFound("User profile not found"));
        Department dept = resolveDepartment(profile.getDepartmentId());
        return new UserInternalSummary(
                profile.getUserId(),
                profile.getFullName(),
                profile.getDepartmentId(),
                dept != null ? dept.getCode() : null,
                profile.getYearOfStudy(),
                profile.getAvatarFileId(),
                profile.isOnboardingCompleted(),
                profile.getReliabilityScore()
        );
    }

    /**
     * Checks whether either user has blocked the other.
     */
    @Transactional(readOnly = true)
    public boolean isBlocked(Long userA, Long userB) {
        return isBlockedBetween(userA, userB);
    }

    /**
     * Fetches a peer or senior's public profile while enforcing block rules and privacy settings.
     */
    @Transactional(readOnly = true)
    public PublicProfileResponse getPublicProfile(Long viewerUserId, Long targetUserId) {
        if (!viewerUserId.equals(targetUserId) && isBlockedBetween(viewerUserId, targetUserId)) {
            throw new BusinessException(ErrorCode.USER_BLOCKED, "You cannot view this user's profile");
        }

        Profile profile = profileRepository.findByUserId(targetUserId)
                .orElseThrow(() -> BusinessException.notFound("User profile not found"));

        PrivacySetting privacy = privacySettingRepository.findById(targetUserId)
                .orElseGet(() -> defaultPrivacy(targetUserId));

        Department dept = resolveDepartment(profile.getDepartmentId());
        boolean isOwner = viewerUserId.equals(targetUserId);

        return new PublicProfileResponse(
                profile.getUserId(),
                profile.getFullName(),
                profile.getDisplayName(),
                profile.getDepartmentId(),
                dept != null ? dept.getName() : null,
                dept != null ? dept.getCode() : null,
                (isOwner || privacy.isShowYear()) ? profile.getYearOfStudy() : null,
                (isOwner || privacy.isShowYear()) ? profile.getDivision() : null,
                profile.getBio(),
                profile.getAvatarFileId(),
                profile.getLinkedinUrl(),
                profile.getGithubUrl(),
                profile.getPortfolioUrl(),
                readListJson(profile.getSkillsKnownSummaryJson()),
                readListJson(profile.getSkillsWantedSummaryJson()),
                readListJson(profile.getLanguagesJson()),
                profile.getReliabilityScore(),
                (isOwner || privacy.isShowTranscript()) ? profile.getTranscriptSlug() : null
        );
    }

    /**
     * Idempotently provisions or updates profile defaults when {@code user.verified} is consumed.
     */
    @Transactional
    public void provisionFromVerificationEvent(DomainPayloads.UserVerifiedPayload payload) {
        Profile profile = profileRepository.findByUserId(payload.userId()).orElseGet(Profile::new);
        profile.setTenantId(TenantContext.getTenantId());
        profile.setUserId(payload.userId());
        if (profile.getFullName() == null || profile.getFullName().isBlank()) {
            profile.setFullName(payload.fullName());
        }
        if (profile.getPrnNumber() == null && payload.prnNumber() != null) {
            profile.setPrnNumber(payload.prnNumber().toUpperCase());
        }
        if (profile.getDepartmentId() == null) {
            profile.setDepartmentId(payload.departmentId());
        }
        if (profile.getYearOfStudy() == null) {
            profile.setYearOfStudy(payload.yearOfStudy());
        }
        if (profile.getDivision() == null && payload.division() != null) {
            profile.setDivision(payload.division().toUpperCase());
        }
        if (profile.getTranscriptSlug() == null) {
            profile.setTranscriptSlug(generateTranscriptSlug());
        }
        profile.setProfileCompleteness(calculateCompleteness(profile));
        profileRepository.save(profile);

        ensureDefaultsExist(payload.userId());
    }

    /**
     * Marks a suspended user's profile unsearchable.
     */
    @Transactional
    public void markSuspended(Long userId) {
        PrivacySetting privacy = privacySettingRepository.findById(userId)
                .orElseGet(() -> defaultPrivacy(userId));
        privacy.setSearchable(false);
        privacySettingRepository.save(privacy);
    }

    public int calculateCompleteness(Profile profile) {
        int score = 0;
        if (notBlank(profile.getFullName())
                && notBlank(profile.getPrnNumber())
                && profile.getDepartmentId() != null
                && profile.getYearOfStudy() != null
                && notBlank(profile.getDivision())) {
            score += 30;
        }
        if (profile.getBio() != null && profile.getBio().trim().length() >= 20) {
            score += 20;
        }
        if (!readListJson(profile.getSkillsKnownSummaryJson()).isEmpty()) {
            score += 15;
        }
        if (!readListJson(profile.getSkillsWantedSummaryJson()).isEmpty()) {
            score += 15;
        }
        if (notBlank(profile.getAvatarFileId())) {
            score += 10;
        }
        if (notBlank(profile.getGithubUrl())
                || notBlank(profile.getLinkedinUrl())
                || notBlank(profile.getPortfolioUrl())) {
            score += 10;
        }
        return score;
    }

    private Profile getOrCreateBaseProfile(CurrentUser currentUser) {
        return profileRepository.findByUserId(currentUser.userId()).orElseGet(() -> {
            Profile p = new Profile();
            p.setTenantId(currentUser.tenantId() != null ? currentUser.tenantId() : TenantContext.DEFAULT_TENANT_ID);
            p.setUserId(currentUser.userId());
            String fallbackName = currentUser.email() != null && currentUser.email().contains("@")
                    ? currentUser.email().substring(0, currentUser.email().indexOf('@'))
                    : "Campus Member";
            p.setFullName(fallbackName);
            p.setTranscriptSlug(generateTranscriptSlug());
            Profile saved = profileRepository.save(p);
            ensureDefaultsExist(currentUser.userId());
            return saved;
        });
    }

    private void ensureDefaultsExist(Long userId) {
        if (!privacySettingRepository.existsById(userId)) {
            privacySettingRepository.save(defaultPrivacy(userId));
        }
        if (notificationPreferenceRepository.findByUserIdOrderByChannelAscEventGroupAsc(userId).isEmpty()) {
            for (String channel : DEFAULT_CHANNELS) {
                for (String group : DEFAULT_EVENT_GROUPS) {
                    NotificationPreference pref = new NotificationPreference();
                    pref.setUserId(userId);
                    pref.setChannel(channel);
                    pref.setEventGroup(group);
                    pref.setEnabled(true);
                    notificationPreferenceRepository.save(pref);
                }
            }
        }
    }

    private PrivacySetting defaultPrivacy(Long userId) {
        PrivacySetting setting = new PrivacySetting();
        setting.setUserId(userId);
        return setting;
    }

    private boolean isBlockedBetween(Long userA, Long userB) {
        return blockedUserRepository.existsByBlockerIdAndBlockedId(userA, userB)
                || blockedUserRepository.existsByBlockerIdAndBlockedId(userB, userA);
    }

    private void validateDepartment(Long tenantId, Long departmentId) {
        if (!departmentRepository.existsByIdAndTenantId(departmentId, tenantId)) {
            throw BusinessException.notFound("Department not found");
        }
    }

    private Department resolveDepartment(Long departmentId) {
        return departmentId == null ? null : departmentRepository.findById(departmentId).orElse(null);
    }

    private ProfileResponse toProfileResponse(Profile profile) {
        Department dept = resolveDepartment(profile.getDepartmentId());
        return new ProfileResponse(
                profile.getUserId(),
                profile.getFullName(),
                profile.getDisplayName(),
                profile.getPrnNumber(),
                profile.getDepartmentId(),
                dept != null ? dept.getName() : null,
                dept != null ? dept.getCode() : null,
                profile.getYearOfStudy(),
                profile.getDivision(),
                profile.getBio(),
                profile.getAvatarFileId(),
                profile.getLinkedinUrl(),
                profile.getGithubUrl(),
                profile.getPortfolioUrl(),
                readListJson(profile.getSkillsKnownSummaryJson()),
                readListJson(profile.getSkillsWantedSummaryJson()),
                readListJson(profile.getLanguagesJson()),
                profile.getTimezone(),
                profile.isOnboardingCompleted(),
                profile.getProfileCompleteness(),
                profile.getReliabilityScore(),
                profile.getTranscriptSlug(),
                profile.getUpdatedAt()
        );
    }

    private void emitProfileUpdated(Profile profile) {
        outboxEventRepository.save(outboxEventFactory.create(
                "Profile",
                String.valueOf(profile.getUserId()),
                EventTopics.PROFILE_UPDATED,
                "user-service",
                Map.of(
                        "userId", profile.getUserId(),
                        "fullName", profile.getFullName(),
                        "onboardingCompleted", profile.isOnboardingCompleted(),
                        "profileCompleteness", profile.getProfileCompleteness()
                )
        ));
    }

    private String writeListJson(List<String> values) {
        if (values == null) {
            return "[]";
        }
        List<String> cleaned = values.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        try {
            return objectMapper.writeValueAsString(cleaned);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize profile list", ex);
        }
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

    private String generateTranscriptSlug() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
