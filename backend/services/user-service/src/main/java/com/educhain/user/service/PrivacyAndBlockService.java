package com.educhain.user.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.user.dto.BlockedUserDto;
import com.educhain.user.dto.NotificationPreferenceDto;
import com.educhain.user.dto.PrivacySettingsDto;
import com.educhain.user.entity.BlockedUser;
import com.educhain.user.entity.NotificationPreference;
import com.educhain.user.entity.PrivacySetting;
import com.educhain.user.entity.Profile;
import com.educhain.user.repository.BlockedUserRepository;
import com.educhain.user.repository.NotificationPreferenceRepository;
import com.educhain.user.repository.PrivacySettingRepository;
import com.educhain.user.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Manages user privacy toggles, notification channel preferences, and block lists.
 */
@Service
@RequiredArgsConstructor
public class PrivacyAndBlockService {

    private final PrivacySettingRepository privacyRepository;
    private final NotificationPreferenceRepository notificationPrefRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final ProfileRepository profileRepository;

    @Transactional(readOnly = true)
    public PrivacySettingsDto getPrivacy(Long userId) {
        PrivacySetting setting = privacyRepository.findById(userId).orElseGet(() -> {
            PrivacySetting s = new PrivacySetting();
            s.setUserId(userId);
            return s;
        });
        return toPrivacyDto(setting);
    }

    @Transactional
    public PrivacySettingsDto updatePrivacy(Long userId, PrivacySettingsDto dto) {
        PrivacySetting setting = privacyRepository.findById(userId).orElseGet(() -> {
            PrivacySetting s = new PrivacySetting();
            s.setUserId(userId);
            return s;
        });
        setting.setShowEmail(dto.showEmail());
        setting.setShowYear(dto.showYear());
        setting.setShowCredits(dto.showCredits());
        setting.setShowInLeaderboard(dto.showInLeaderboard());
        setting.setShowTranscript(dto.showTranscript());
        setting.setSearchable(dto.searchable());
        return toPrivacyDto(privacyRepository.save(setting));
    }

    @Transactional(readOnly = true)
    public List<NotificationPreferenceDto> getNotificationPreferences(Long userId) {
        return notificationPrefRepository.findByUserIdOrderByChannelAscEventGroupAsc(userId).stream()
                .map(p -> new NotificationPreferenceDto(
                        p.getChannel(), p.getEventGroup(), p.isEnabled(), p.getQuietStart(), p.getQuietEnd()))
                .toList();
    }

    @Transactional
    public List<NotificationPreferenceDto> replaceNotificationPreferences(
            Long userId,
            List<NotificationPreferenceDto> preferences
    ) {
        notificationPrefRepository.deleteByUserId(userId);
        List<NotificationPreference> entities = preferences.stream().map(dto -> {
            NotificationPreference entity = new NotificationPreference();
            entity.setUserId(userId);
            entity.setChannel(dto.channel());
            entity.setEventGroup(dto.eventGroup());
            entity.setEnabled(dto.enabled());
            entity.setQuietStart(dto.quietStart());
            entity.setQuietEnd(dto.quietEnd());
            return entity;
        }).toList();
        return notificationPrefRepository.saveAll(entities).stream()
                .map(p -> new NotificationPreferenceDto(
                        p.getChannel(), p.getEventGroup(), p.isEnabled(), p.getQuietStart(), p.getQuietEnd()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BlockedUserDto> listBlockedUsers(Long userId) {
        return blockedUserRepository.findByBlockerIdOrderByCreatedAtDesc(userId).stream()
                .map(b -> {
                    String name = profileRepository.findByUserId(b.getBlockedId())
                            .map(Profile::getFullName)
                            .orElse("User #" + b.getBlockedId());
                    return new BlockedUserDto(b.getBlockedId(), name, b.getCreatedAt());
                })
                .toList();
    }

    @Transactional
    public void blockUser(Long blockerId, Long targetUserId) {
        if (blockerId.equals(targetUserId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "You cannot block yourself");
        }
        if (!blockedUserRepository.existsByBlockerIdAndBlockedId(blockerId, targetUserId)) {
            BlockedUser block = new BlockedUser();
            block.setBlockerId(blockerId);
            block.setBlockedId(targetUserId);
            blockedUserRepository.save(block);
        }
    }

    @Transactional
    public void unblockUser(Long blockerId, Long targetUserId) {
        blockedUserRepository.deleteByBlockerIdAndBlockedId(blockerId, targetUserId);
    }

    private PrivacySettingsDto toPrivacyDto(PrivacySetting s) {
        return new PrivacySettingsDto(
                s.isShowEmail(),
                s.isShowYear(),
                s.isShowCredits(),
                s.isShowInLeaderboard(),
                s.isShowTranscript(),
                s.isSearchable()
        );
    }
}
