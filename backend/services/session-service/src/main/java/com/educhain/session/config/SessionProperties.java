package com.educhain.session.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed configuration properties under {@code educhain.session}.
 */
@Data
@ConfigurationProperties(prefix = "educhain.session")
public class SessionProperties {

    private boolean outboxRelayEnabled = true;
    private boolean noShowJobEnabled = true;
    private boolean autoCompleteJobEnabled = true;
    private String userServiceUrl = "http://localhost:8082";
    private String exchangeServiceUrl = "http://localhost:8084";
    private int cacheMinutes = 5;
    private int joinEarlyMinutes = 10;
    private int joinGraceAfterEndMinutes = 30;
    private int noShowThresholdMinutes = 10;
    private int autoCompleteHours = 24;
    private Jitsi jitsi = new Jitsi();

    @Data
    public static class Jitsi {
        private String domain = "meet.jit.si";
        private boolean jwtEnabled = false;
        private String appId = "educhain";
        private String appSecret = "change_me_jitsi_hs256_secret_at_least_32_chars";
        private int tokenTtlMinutes = 120;
    }
}
