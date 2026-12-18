package com.educhain.user;

import com.educhain.common.events.model.EventEnvelope;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.user.entity.PrivacySetting;
import com.educhain.user.entity.Profile;
import com.educhain.user.event.UserEventListener;
import com.educhain.user.repository.PrivacySettingRepository;
import com.educhain.user.repository.ProcessedEventRepository;
import com.educhain.user.repository.ProfileRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class UserEventListenerTest {

    @Autowired
    private UserEventListener userEventListener;
    @Autowired
    private ProfileRepository profileRepository;
    @Autowired
    private PrivacySettingRepository privacySettingRepository;
    @Autowired
    private ProcessedEventRepository processedEventRepository;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void userVerifiedEventCreatesProfileIdempotentlyAndSuspendMarksUnsearchable() throws Exception {
        var verifiedPayload = new DomainPayloads.UserVerifiedPayload(
                501L, "sneha@college.edu.in", "Sneha Kulkarni", "PRN2026501", 2L, 4, "B", "MENTOR");
        var verifiedEnvelope = EventEnvelope.of(EventTopics.USER_VERIFIED, "auth-service", verifiedPayload);
        String verifiedJson = objectMapper.writeValueAsString(verifiedEnvelope);

        userEventListener.onUserVerified(verifiedJson);
        userEventListener.onUserVerified(verifiedJson); // duplicate delivery must be ignored

        Profile profile = profileRepository.findByUserId(501L).orElseThrow();
        assertThat(profile.getFullName()).isEqualTo("Sneha Kulkarni");
        assertThat(profile.getPrnNumber()).isEqualTo("PRN2026501");
        assertThat(profile.getDepartmentId()).isEqualTo(2L);
        assertThat(profile.getTranscriptSlug()).isNotBlank();
        assertThat(processedEventRepository.existsById(verifiedEnvelope.eventId())).isTrue();

        var suspendedEnvelope = EventEnvelope.of(
                EventTopics.USER_SUSPENDED,
                "auth-service",
                new DomainPayloads.UserSuspendedPayload(501L, "Misconduct", Instant.now().plusSeconds(3600))
        );
        userEventListener.onUserSuspended(objectMapper.writeValueAsString(suspendedEnvelope));

        PrivacySetting privacy = privacySettingRepository.findById(501L).orElseThrow();
        assertThat(privacy.isSearchable()).isFalse();
    }
}
