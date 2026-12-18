package com.educhain.common.security.jwt;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT / JWKS verification properties shared across microservices.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.security.jwt")
public class JwtProperties {
    /**
     * JWKS endpoint URL (e.g. {@code http://auth-service:8081/api/auth/.well-known/jwks.json}).
     */
    private String jwksUri;

    /**
     * Optional PEM public key path fallback when JWKS is not used.
     */
    private String publicKeyPath;

    /**
     * JWKS cache TTL in minutes (spec Section 13.1: 10 minutes).
     */
    private long jwksCacheMinutes = 10;

    /**
     * Shared HMAC secret for short-lived internal service-to-service JWTs ({@code aud=internal}).
     */
    private String internalSecret = "";

    /**
     * Expected JWT issuer if configured.
     */
    private String issuer = "educhain-auth";
}
