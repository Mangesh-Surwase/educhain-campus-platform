package com.educhain.session.video;

import com.educhain.session.config.SessionProperties;
import com.educhain.session.entity.SessionMode;
import com.educhain.session.entity.VideoProviderType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JitsiVideoProviderTest {

    @Test
    void issuesUnsignedTokenWhenJwtDisabledAndHs256JwtWhenEnabled() {
        SessionProperties props = new SessionProperties();
        props.getJitsi().setDomain("meet.jit.si");
        props.getJitsi().setJwtEnabled(false);

        JitsiVideoProvider provider = new JitsiVideoProvider(props);
        String room = provider.createRoom(42L, 100L, SessionMode.PEER_1ON1);
        assertThat(room).startsWith("EduChainSession-B42-");

        VideoJoinToken devToken = provider.issueJoinToken(
                room, 103L, "Arjun Mentor", "arjun@college.edu.in", true, SessionMode.PEER_1ON1);
        assertThat(devToken.provider()).isEqualTo(VideoProviderType.JITSI);
        assertThat(devToken.domain()).isEqualTo("meet.jit.si");
        assertThat(devToken.jwt()).isNull();
        assertThat(devToken.moderator()).isTrue();

        props.getJitsi().setDomain("jitsi.campus.edu.in");
        props.getJitsi().setJwtEnabled(true);
        props.getJitsi().setAppId("educhain-campus");
        props.getJitsi().setAppSecret("super_secret_jitsi_key_with_more_than_32_bytes");

        VideoJoinToken signed = provider.issueJoinToken(
                room, 101L, "Riya Sharma", "riya@college.edu.in", false, SessionMode.MENTOR_1ON1);
        assertThat(signed.jwt()).isNotBlank();
        assertThat(signed.moderator()).isFalse();

        Claims claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(props.getJitsi().getAppSecret().getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(signed.jwt())
                .getPayload();

        assertThat(claims.getIssuer()).isEqualTo("educhain-campus");
        assertThat(claims.getSubject()).isEqualTo("jitsi.campus.edu.in");
        assertThat(claims.getAudience()).contains("jitsi");
        assertThat(claims.get("room", String.class)).isEqualTo(room);
        assertThat(claims.get("moderator", Boolean.class)).isFalse();
        @SuppressWarnings("unchecked")
        Map<String, Object> context = claims.get("context", Map.class);
        assertThat(context).containsKey("user");
    }
}
