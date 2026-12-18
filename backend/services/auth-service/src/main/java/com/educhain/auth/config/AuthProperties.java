package com.educhain.auth.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Configuration properties governing campus registration, OTP rules, JWT/cookies, TOTP, and admin bootstrap.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.auth")
public class AuthProperties {

    private List<String> allowedDomains = List.of("college.edu.in");
    private String mailFrom = "no-reply@educhain.local";
    private long otpTtlMinutes = 10;
    private int otpMaxAttempts = 5;
    private long otpResendCooldownSeconds = 60;
    private long passwordResetTtlMinutes = 15;
    private int maxFailedLoginAttempts = 5;
    private long accountLockMinutes = 15;
    private String totpIssuer = "EduChain";
    private String frontendResetUrl = "http://localhost:5173/reset";
    private boolean outboxRelayEnabled = true;
    private JwtSettings jwt = new JwtSettings();
    private SeedAdmin seedAdmin = new SeedAdmin();

    @Getter
    @Setter
    public static class JwtSettings {
        private String privateKeyPath = "";
        private String publicKeyPath = "";
        private String keyId = "educhain-rs256-1";
        private String issuer = "educhain-auth";
        private long accessTtlMinutes = 15;
        private long adminAccessTtlMinutes = 10;
        private long refreshTtlDays = 7;
        private long adminRefreshTtlHours = 8;
        private boolean cookieSecure = false;
        private String refreshCookieName = "educhain_refresh";
    }

    @Getter
    @Setter
    public static class SeedAdmin {
        private String email;
        private String password;
        private String fullName = "Campus Faculty Admin";
    }
}
