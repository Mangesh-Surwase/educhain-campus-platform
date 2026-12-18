package com.educhain.session.video;

import com.educhain.session.config.SessionProperties;
import com.educhain.session.entity.SessionMode;
import com.educhain.session.entity.VideoProviderType;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

/**
 * Jitsi Meet room provider supporting both unsigned public/dev rooms ({@code meet.jit.si})
 * and HS256 JWT-signed self-hosted Jitsi rooms.
 */
@Component
@RequiredArgsConstructor
public class JitsiVideoProvider implements VideoProvider {

    private final SessionProperties properties;

    @Override
    public String createRoom(Long bookingId, Long sessionSeedId, SessionMode mode) {
        String prefix = mode == SessionMode.BROADCAST_WEBINAR ? "EduChainBroadcast" : "EduChainSession";
        String key = bookingId != null ? "B" + bookingId : "S" + sessionSeedId;
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return prefix + "-" + key + "-" + suffix;
    }

    @Override
    public VideoJoinToken issueJoinToken(
            String roomName,
            Long userId,
            String displayName,
            String email,
            boolean moderator,
            SessionMode sessionMode
    ) {
        SessionProperties.Jitsi jitsi = properties.getJitsi();
        Instant now = Instant.now();
        Instant expiresAt = now.plus(Math.max(5, jitsi.getTokenTtlMinutes()), ChronoUnit.MINUTES);

        String jwt = null;
        if (jitsi.isJwtEnabled()) {
            SecretKey key = Keys.hmacShaKeyFor(padSecret(jitsi.getAppSecret()));
            jwt = Jwts.builder()
                    .issuer(jitsi.getAppId())
                    .subject(jitsi.getDomain())
                    .audience().add("jitsi").and()
                    .claim("room", roomName)
                    .claim("moderator", moderator)
                    .claim("context", Map.of(
                            "user", Map.of(
                                    "id", String.valueOf(userId),
                                    "name", displayName != null ? displayName : "Peer #" + userId,
                                    "email", email != null ? email : ""
                            )
                    ))
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(expiresAt))
                    .signWith(key, Jwts.SIG.HS256)
                    .compact();
        }

        return new VideoJoinToken(
                VideoProviderType.JITSI,
                jitsi.getDomain(),
                roomName,
                jwt,
                moderator,
                sessionMode,
                expiresAt
        );
    }

    private static byte[] padSecret(String secret) {
        String effective = secret == null ? "educhain_dev_jitsi_secret_32chars" : secret;
        byte[] raw = effective.getBytes(StandardCharsets.UTF_8);
        if (raw.length >= 32) {
            return raw;
        }
        byte[] padded = new byte[32];
        for (int i = 0; i < padded.length; i++) {
            padded[i] = raw[i % raw.length];
        }
        return padded;
    }
}
