package com.educhain.gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Gateway JWT/JWKS validation settings. Disabled in Phase 0 until auth-service JWKS is live in Phase 1.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "educhain.gateway.security")
public class GatewaySecurityProperties {
    private boolean jwtEnabled = false;
    private String jwksUri = "http://localhost:8081/api/auth/.well-known/jwks.json";
    private long jwksCacheMinutes = 10;
}
