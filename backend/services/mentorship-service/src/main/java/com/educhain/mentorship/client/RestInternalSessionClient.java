package com.educhain.mentorship.client;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.mentorship.config.MentorshipProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Signed internal client provisioning {@code BROADCAST_WEBINAR} and {@code MENTOR_1ON1} rooms in {@code session-service}.
 */
@Slf4j
@Component
public class RestInternalSessionClient implements SessionGatewayPort {

    private final RestClient restClient;
    private final InternalServiceTokenService internalTokenService;

    public RestInternalSessionClient(
            RestClient.Builder builder,
            MentorshipProperties properties,
            InternalServiceTokenService internalTokenService
    ) {
        this.restClient = builder.baseUrl(properties.getSessionServiceUrl()).build();
        this.internalTokenService = internalTokenService;
    }

    @Override
    public Optional<Long> provisionBroadcastRoom(
            Long hostId, String title, Instant scheduledStart, int durationMinutes, int maxCapacity) {
        try {
            ProvisionResponse res = restClient.post()
                    .uri("/internal/sessions/broadcasts")
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("mentorship-service"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "hostId", hostId,
                            "title", title,
                            "scheduledStart", scheduledStart,
                            "durationMinutes", durationMinutes,
                            "maxCapacity", maxCapacity
                    ))
                    .retrieve()
                    .body(ProvisionResponse.class);
            return res != null ? Optional.ofNullable(res.sessionId()) : Optional.empty();
        } catch (Exception ex) {
            log.warn("Unable to provision broadcast room in session-service: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void addBroadcastParticipant(Long sessionId, Long studentId) {
        if (sessionId == null || studentId == null) return;
        try {
            restClient.post()
                    .uri("/internal/sessions/{sessionId}/participants/{userId}", sessionId, studentId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("mentorship-service"))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Unable to add participant {} to session {}: {}", studentId, sessionId, ex.getMessage());
        }
    }

    @Override
    public void removeBroadcastParticipant(Long sessionId, Long studentId) {
        if (sessionId == null || studentId == null) return;
        try {
            restClient.delete()
                    .uri("/internal/sessions/{sessionId}/participants/{userId}", sessionId, studentId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("mentorship-service"))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Unable to remove participant {} from session {}: {}", studentId, sessionId, ex.getMessage());
        }
    }

    @Override
    public void cancelSession(Long sessionId) {
        if (sessionId == null) return;
        try {
            restClient.post()
                    .uri("/internal/sessions/{sessionId}/cancel", sessionId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("mentorship-service"))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Unable to cancel session {}: {}", sessionId, ex.getMessage());
        }
    }

    @Override
    public Optional<Long> provisionOfficeHourRoom(
            Long mentorId, Long studentId, Instant scheduledStart, Instant scheduledEnd, String topic) {
        try {
            ProvisionResponse res = restClient.post()
                    .uri("/internal/sessions/office-hours")
                    .header(InternalAuthFilter.INTERNAL_HEADER, internalTokenService.issueToken("mentorship-service"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "mentorId", mentorId,
                            "studentId", studentId,
                            "scheduledStart", scheduledStart,
                            "scheduledEnd", scheduledEnd,
                            "topic", topic != null ? topic : "Mentor Office Hour"
                    ))
                    .retrieve()
                    .body(ProvisionResponse.class);
            return res != null ? Optional.ofNullable(res.sessionId()) : Optional.empty();
        } catch (Exception ex) {
            log.warn("Unable to provision office-hour room in session-service: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public record ProvisionResponse(Long sessionId, String roomName) {
    }
}
