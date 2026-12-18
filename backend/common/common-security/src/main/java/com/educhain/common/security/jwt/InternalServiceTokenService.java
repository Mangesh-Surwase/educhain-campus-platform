package com.educhain.common.security.jwt;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.model.PortalType;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Issues and verifies short-lived (60 s) internal JWTs ({@code aud=internal}) for service-to-service calls.
 */
public class InternalServiceTokenService {

    private static final long INTERNAL_TOKEN_TTL_SECONDS = 60L;
    private final byte[] secretBytes;

    public InternalServiceTokenService(String internalSecret) {
        this.secretBytes = internalSecret == null ? new byte[0] : internalSecret.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Generates a 60-second signed internal token identifying the calling microservice.
     */
    public String issueToken(String serviceName) {
        if (secretBytes.length < 32) {
            throw new IllegalStateException("INTERNAL_SERVICE_SECRET must be at least 32 bytes");
        }
        try {
            Instant now = Instant.now();
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .subject(serviceName)
                    .audience(PortalType.INTERNAL.getAudience())
                    .issueTime(Date.from(now))
                    .expirationTime(Date.from(now.plusSeconds(INTERNAL_TOKEN_TTL_SECONDS)))
                    .jwtID(UUID.randomUUID().toString())
                    .build();
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secretBytes));
            return jwt.serialize();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to sign internal service token", ex);
        }
    }

    /**
     * Verifies an internal token and returns the calling service name.
     */
    public String verifyToken(String token) {
        if (secretBytes.length < 32 || token == null || token.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Missing or unconfigured internal token");
        }
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!jwt.verify(new MACVerifier(secretBytes))) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid internal token signature");
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Date exp = claims.getExpirationTime();
            if (exp == null || exp.toInstant().isBefore(Instant.now())) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "Internal token expired");
            }
            if (claims.getAudience() == null || !claims.getAudience().contains(PortalType.INTERNAL.getAudience())) {
                throw new BusinessException(ErrorCode.WRONG_PORTAL, "Invalid internal token audience");
            }
            return claims.getSubject();
        } catch (BusinessException ex) {
            throw ex;
        } catch (ParseException | JOSEException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid internal token");
        }
    }
}
