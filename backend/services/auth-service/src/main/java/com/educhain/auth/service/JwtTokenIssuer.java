package com.educhain.auth.service;

import com.educhain.auth.config.AuthProperties;
import com.educhain.auth.entity.Role;
import com.educhain.auth.entity.User;
import com.educhain.common.security.model.PortalType;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Issues RS256 portal-scoped access tokens carrying {@code sub}, {@code tenantId}, {@code roles}, {@code aud}, and {@code email}.
 */
@Service
@RequiredArgsConstructor
public class JwtTokenIssuer {

    private final JwtKeyProvider keyProvider;
    private final AuthProperties properties;

    /**
     * Generates a signed RS256 access token for the specified portal audience.
     */
    public String issueAccessToken(User user, PortalType portal) {
        long ttlMinutes = portal == PortalType.ADMIN
                ? properties.getJwt().getAdminAccessTtlMinutes()
                : properties.getJwt().getAccessTtlMinutes();
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(ttlMinutes * 60L);
        List<String> roles = user.getRoles().stream().map(Role::getName).sorted().toList();

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(user.getId()))
                .issuer(properties.getJwt().getIssuer())
                .audience(portal.getAudience())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(exp))
                .jwtID(UUID.randomUUID().toString())
                .claim("tenantId", user.getTenantId())
                .claim("email", user.getEmail())
                .claim("roles", roles)
                .build();

        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(keyProvider.getRsaKey().getKeyID())
                .type(JOSEObjectType.JWT)
                .build();

        SignedJWT jwt = new SignedJWT(header, claims);
        try {
            jwt.sign(new RSASSASigner(keyProvider.getPrivateKey()));
            return jwt.serialize();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to sign RS256 access token", ex);
        }
    }

    public long accessTokenTtlSeconds(PortalType portal) {
        long mins = portal == PortalType.ADMIN
                ? properties.getJwt().getAdminAccessTtlMinutes()
                : properties.getJwt().getAccessTtlMinutes();
        return mins * 60L;
    }
}
