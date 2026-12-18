package com.educhain.communication.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.communication.client.UserDirectoryPort;
import com.educhain.communication.config.CommunicationProperties;
import com.educhain.communication.dto.NotificationDto;
import com.educhain.communication.dto.NotificationPreferencesDto;
import com.educhain.communication.dto.UpdateNotificationPreferencesRequest;
import com.educhain.communication.entity.NotificationPreference;
import com.educhain.communication.entity.UserContact;
import com.educhain.communication.mongo.NotificationDoc;
import com.educhain.communication.repository.NotificationPreferenceRepository;
import com.educhain.communication.repository.UserContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Manages notification persistence, channel preferences, quiet hours, and email dispatch.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");

    private final NotificationStore notificationStore;
    private final NotificationPreferenceRepository preferenceRepository;
    private final UserContactRepository contactRepository;
    private final NotificationEmailSender emailSender;
    private final UserDirectoryPort userDirectoryPort;
    private final CommunicationProperties properties;
    private final ObjectProvider<SimpMessagingTemplate> messagingTemplateProvider;

    /**
     * Stores or updates local contact details emitted on {@code user.verified}.
     */
    @Transactional
    public void upsertUserContact(Long userId, String email, String fullName) {
        if (userId == null || email == null || email.isBlank()) {
            return;
        }
        UserContact contact = contactRepository.findById(userId).orElseGet(UserContact::new);
        contact.setUserId(userId);
        contact.setEmail(email.trim());
        contact.setFullName(fullName != null ? fullName.trim() : null);
        contact.setUpdatedAt(Instant.now());
        contactRepository.save(contact);
    }

    /**
     * Dispatches an in-app notification and optional HTML email respecting user preferences and quiet hours.
     */
    @Transactional
    public NotificationDto dispatch(
            Long userId,
            String type,
            String title,
            String body,
            String deepLink,
            boolean urgent,
            String emailTemplate
    ) {
        if (userId == null) {
            return null;
        }
        NotificationPreference pref = getOrCreatePreference(userId);
        Instant now = Instant.now();
        boolean inQuietHours = !urgent && isWithinQuietHours(pref, LocalTime.now(IST_ZONE));

        Map<String, String> channels = new LinkedHashMap<>();
        NotificationDoc saved = null;

        if (pref.isInAppEnabled() || urgent) {
            NotificationDoc doc = new NotificationDoc();
            doc.setUserId(userId);
            doc.setType(type);
            doc.setTitle(title);
            doc.setBody(body);
            doc.setDeepLink(deepLink);
            doc.setUrgent(urgent);
            channels.put("IN_APP", "DELIVERED");
            doc.setChannelStatus(channels);
            doc.setCreatedAt(now);
            saved = notificationStore.save(doc);
        } else {
            channels.put("IN_APP", "SUPPRESSED");
        }

        if (emailTemplate != null && (urgent || (pref.isEmailEnabled() && !inQuietHours))) {
            UserContact contact = contactRepository.findById(userId).orElse(null);
            if (contact != null) {
                String recipientName = contact.getFullName() != null ? contact.getFullName() : resolveName(userId);
                String actionUrl = buildDeepUrl(deepLink);
                boolean sent = emailSender.sendTemplatedEmail(
                        contact.getEmail(),
                        "EduChain – " + title,
                        emailTemplate,
                        Map.of(
                                "recipientName", recipientName,
                                "title", title,
                                "body", body,
                                "urgent", urgent,
                                "actionUrl", actionUrl
                        )
                );
                channels.put("EMAIL", sent ? "SENT" : "SKIPPED");
                if (saved != null) {
                    saved.setChannelStatus(channels);
                    saved = notificationStore.save(saved);
                }
            }
        }

        NotificationDto resultDto = saved != null ? toDto(saved) : null;
        if (resultDto != null) {
            messagingTemplateProvider.ifAvailable(template ->
                    template.convertAndSendToUser(String.valueOf(userId), "/queue/notifications", resultDto));
        }
        return resultDto;
    }

    /**
     * Checks whether offline chat message notifications/digests are enabled for the given user.
     */
    @Transactional(readOnly = true)
    public boolean isChatDigestEnabled(Long userId) {
        return preferenceRepository.findByUserId(userId)
                .map(NotificationPreference::isChatDigestEnabled)
                .orElse(true);
    }

    /**
     * Dispatches a high-priority safety incident alert directly to the configured Faculty Admin inbox.
     */
    public void sendUrgentAdminAlert(String title, String body, String deepLink) {
        emailSender.sendTemplatedEmail(
                properties.getAdminAlertEmail(),
                "[URGENT SAFETY ALERT] " + title,
                "urgent-safety-alert",
                Map.of(
                        "recipientName", "Faculty Safety Admin",
                        "title", title,
                        "body", body,
                        "urgent", true,
                        "actionUrl", buildDeepUrl(deepLink)
                )
        );
    }

    /**
     * Lists caller notifications ordered newest-first, optionally filtered to unread entries only.
     */
    public Page<NotificationDto> listForUser(Long userId, boolean unreadOnly, int page, int size) {
        return notificationStore.findByUser(userId, unreadOnly, PageRequest.of(page, size))
                .map(this::toDto);
    }

    /**
     * Counts unread in-app notifications for the caller.
     */
    public long countUnread(Long userId) {
        return notificationStore.countUnread(userId);
    }

    /**
     * Marks a single notification read after validating ownership.
     */
    public NotificationDto markRead(Long userId, String notificationId) {
        NotificationDoc doc = notificationStore.findById(notificationId)
                .orElseThrow(() -> BusinessException.notFound("Notification not found: " + notificationId));
        if (!userId.equals(doc.getUserId())) {
            throw BusinessException.forbidden("You do not own this notification");
        }
        if (doc.getReadAt() == null) {
            doc.setReadAt(Instant.now());
            doc = notificationStore.save(doc);
        }
        return toDto(doc);
    }

    /**
     * Marks all unread notifications read for the caller and returns the updated count.
     */
    public int markAllRead(Long userId) {
        return notificationStore.markAllRead(userId, Instant.now());
    }

    /**
     * Retrieves the caller's notification channel preferences (auto-initialized on first access).
     */
    @Transactional
    public NotificationPreferencesDto getPreferences(Long userId) {
        return toPrefDto(getOrCreatePreference(userId));
    }

    /**
     * Updates channel toggles and optional IST quiet hours for the caller.
     */
    @Transactional
    public NotificationPreferencesDto updatePreferences(Long userId, UpdateNotificationPreferencesRequest req) {
        NotificationPreference pref = getOrCreatePreference(userId);
        pref.setEmailEnabled(req.emailEnabled());
        pref.setInAppEnabled(req.inAppEnabled());
        pref.setChatDigestEnabled(req.chatDigestEnabled());
        pref.setQuietHoursStart(req.quietHoursStart());
        pref.setQuietHoursEnd(req.quietHoursEnd());
        pref.setUpdatedAt(Instant.now());
        return toPrefDto(preferenceRepository.save(pref));
    }

    /**
     * Resolves a peer's display name for notification copy via {@code user_contacts} or {@code user-service}.
     */
    public String resolveName(Long userId) {
        if (userId == null) {
            return "Campus Peer";
        }
        return contactRepository.findById(userId)
                .map(UserContact::getFullName)
                .filter(name -> name != null && !name.isBlank())
                .or(() -> userDirectoryPort.getUserSummary(userId).map(UserDirectoryPort.UserSummary::fullName))
                .orElse("Peer #" + userId);
    }

    private NotificationPreference getOrCreatePreference(Long userId) {
        return preferenceRepository.findByUserId(userId).orElseGet(() -> {
            NotificationPreference pref = new NotificationPreference();
            pref.setUserId(userId);
            pref.setEmailEnabled(true);
            pref.setInAppEnabled(true);
            pref.setChatDigestEnabled(true);
            pref.setUpdatedAt(Instant.now());
            return preferenceRepository.save(pref);
        });
    }

    private boolean isWithinQuietHours(NotificationPreference pref, LocalTime now) {
        if (pref.getQuietHoursStart() == null || pref.getQuietHoursEnd() == null) {
            return false;
        }
        try {
            LocalTime start = LocalTime.parse(pref.getQuietHoursStart());
            LocalTime end = LocalTime.parse(pref.getQuietHoursEnd());
            if (start.equals(end)) {
                return false;
            }
            if (start.isBefore(end)) {
                return !now.isBefore(start) && now.isBefore(end);
            }
            return !now.isBefore(start) || now.isBefore(end);
        } catch (Exception ex) {
            return false;
        }
    }

    private String buildDeepUrl(String deepLink) {
        if (deepLink == null || deepLink.isBlank()) {
            return properties.getFrontendBaseUrl();
        }
        return deepLink.startsWith("http")
                ? deepLink
                : properties.getFrontendBaseUrl() + (deepLink.startsWith("/") ? deepLink : "/" + deepLink);
    }

    private NotificationDto toDto(NotificationDoc doc) {
        return new NotificationDto(
                doc.getId(),
                doc.getUserId(),
                doc.getType(),
                doc.getTitle(),
                doc.getBody(),
                doc.getDeepLink(),
                doc.isUrgent(),
                doc.getChannelStatus(),
                doc.getReadAt(),
                doc.getCreatedAt()
        );
    }

    private NotificationPreferencesDto toPrefDto(NotificationPreference pref) {
        return new NotificationPreferencesDto(
                pref.getUserId(),
                pref.isEmailEnabled(),
                pref.isInAppEnabled(),
                pref.isChatDigestEnabled(),
                pref.getQuietHoursStart(),
                pref.getQuietHoursEnd(),
                pref.getUpdatedAt()
        );
    }
}
