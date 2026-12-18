package com.educhain.communication.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Runtime configuration properties for {@code communication-service}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.communication")
public class CommunicationProperties {

    public enum ProfanityMode {
        MASK,
        REJECT
    }

    private boolean mongoEnabled = true;
    private boolean redisEnabled = true;
    private boolean emailEnabled = true;
    private boolean outboxRelayEnabled = true;
    private String userServiceUrl = "http://localhost:8082";
    private String frontendBaseUrl = "http://localhost:5173";
    private String mailFrom = "no-reply@educhain.local";
    private String adminAlertEmail = "admin@college.edu.in";
    private long defaultTenantId = 1L;
    private int chatRateLimitCount = 20;
    private int chatRateLimitSeconds = 10;
    private long presenceTtlSeconds = 120L;
    private ProfanityMode profanityMode = ProfanityMode.MASK;
    private List<String> profanityTerms = new ArrayList<>(List.of(
            "badword", "abuseword", "spammer", "harass", "idiot", "stupid"
    ));
    private List<String> allowedWsOrigins = new ArrayList<>(List.of(
            "http://localhost:5173",
            "http://localhost:5174",
            "http://localhost:5175"
    ));
}
