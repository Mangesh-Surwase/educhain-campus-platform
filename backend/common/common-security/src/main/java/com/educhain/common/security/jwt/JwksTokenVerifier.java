package com.educhain.common.security.jwt;

import com.educhain.common.core.context.TenantContext;
import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.model.CurrentUser;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSKeySelector;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;

import java.net.URI;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Validates RS256 access tokens against a JWKS endpoint (cached for 10 min) or an explicit {@link RSAPublicKey}.
 */
public class JwksTokenVerifier {

    private final ConfigurableJWTProcessor<SecurityContext> jwtProcessor;

    public JwksTokenVerifier(JwtProperties properties) {
        if (properties.getJwksUri() != null && !properties.getJwksUri().isBlank()) {
            long ttlMs = properties.getJwksCacheMinutes() * 60_000L;
            try {
                JWKSource<SecurityContext> jwkSource = JWKSourceBuilder
                        .create(URI.create(properties.getJwksUri()).toURL())
                        .cache(ttlMs, Math.max(30_000L, ttlMs / 2))
                        .build();
                ConfigurableJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
                JWSKeySelector<SecurityContext> keySelector =
                        new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource);
                processor.setJWSKeySelector(keySelector);
                this.jwtProcessor = processor;
            } catch (Exception ex) {
                throw new IllegalStateException("Invalid JWKS URI: " + properties.getJwksUri(), ex);
            }
        } else {
            this.jwtProcessor = null;
        }
    }

    public JwksTokenVerifier(RSAPublicKey publicKey) {
        ConfigurableJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        JWSKeySelector<SecurityContext> keySelector =
                (header, context) -> List.of(publicKey);
        processor.setJWSKeySelector(keySelector);
        this.jwtProcessor = processor;
    }

    /**
     * Parses and verifies an RS256 JWT access token into {@link CurrentUser}.
     *
     * @param token raw bearer token
     * @return authenticated {@link CurrentUser}
     */
    public CurrentUser verify(String token) {
        if (jwtProcessor == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "JWT verifier is not configured");
        }
        try {
            JWTClaimsSet claims = jwtProcessor.process(token, null);
            Date exp = claims.getExpirationTime();
            if (exp == null || exp.toInstant().isBefore(Instant.now())) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "Access token expired");
            }
            Long userId = Long.parseLong(claims.getSubject());
            Object tenantObj = claims.getClaim("tenantId");
            Long tenantId = tenantObj instanceof Number n ? n.longValue() : TenantContext.DEFAULT_TENANT_ID;
            String email = claims.getStringClaim("email");
            List<String> audiences = claims.getAudience();
            String portal = (audiences != null && !audiences.isEmpty()) ? audiences.get(0) : null;
            Object rolesClaim = claims.getClaim("roles");
            Set<String> roles = extractRoles(rolesClaim);
            return new CurrentUser(userId, tenantId, email, roles, portal);
        } catch (BusinessException ex) {
            throw ex;
        } catch (BadJOSEException | JOSEException | ParseException | NumberFormatException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid access token");
        }
    }

    private Set<String> extractRoles(Object rolesClaim) {
        if (rolesClaim instanceof Collection<?> col) {
            return col.stream().map(Object::toString).collect(Collectors.toUnmodifiableSet());
        }
        return Set.of();
    }
}
