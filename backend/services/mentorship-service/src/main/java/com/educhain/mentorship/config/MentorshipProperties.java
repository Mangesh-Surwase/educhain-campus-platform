package com.educhain.mentorship.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.mentorship")
public class MentorshipProperties {
    private boolean outboxRelayEnabled = true;
    private boolean checkInReminderEnabled = true;
    private String userServiceUrl = "http://localhost:8082";
    private String skillServiceUrl = "http://localhost:8083";
    private String sessionServiceUrl = "http://localhost:8085";
    private long defaultTenantId = 1L;
    private int defaultMaxActiveMentees = 5;
}
