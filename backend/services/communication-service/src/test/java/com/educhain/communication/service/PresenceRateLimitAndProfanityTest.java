package com.educhain.communication.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.communication.config.CommunicationProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PresenceRateLimitAndProfanityTest {

    @Test
    @SuppressWarnings("unchecked")
    void redisPresenceTracksSessionsAndDeletesKeyOnLastDisconnect() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        SetOperations<String, String> setOps = mock(SetOperations.class);
        ValueOperations<String, String> valOps = mock(ValueOperations.class);
        when(redis.opsForSet()).thenReturn(setOps);
        when(redis.opsForValue()).thenReturn(valOps);

        CommunicationProperties props = new CommunicationProperties();
        props.setPresenceTtlSeconds(90L);
        RedisPresenceService service = new RedisPresenceService(redis, props);

        service.markOnline(42L, "sess-1");
        verify(setOps).add("presence:sessions:42", "sess-1");
        verify(valOps).set("presence:user:42", "ONLINE", Duration.ofSeconds(90L));

        when(setOps.size("presence:sessions:42")).thenReturn(1L);
        service.markOffline(42L, "sess-1");
        verify(redis, never()).delete("presence:user:42");

        when(setOps.size("presence:sessions:42")).thenReturn(0L);
        service.markOffline(42L, "sess-2");
        verify(redis).delete("presence:user:42");
        verify(redis).delete("presence:sessions:42");

        when(redis.hasKey("presence:user:42")).thenReturn(true);
        assertThat(service.isOnline(42L)).isTrue();
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisRateLimiterBlocksAboveTwentyMessagesPerTenSeconds() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ZSetOperations<String, String> zset = mock(ZSetOperations.class);
        when(redis.opsForZSet()).thenReturn(zset);

        CommunicationProperties props = new CommunicationProperties();
        props.setChatRateLimitCount(20);
        props.setChatRateLimitSeconds(10);
        RedisChatRateLimiter limiter = new RedisChatRateLimiter(redis, props);

        when(zset.zCard("rate:chat:99")).thenReturn(19L);
        limiter.checkAndConsume(99L);
        verify(zset).add(eq("rate:chat:99"), anyString(), anyDouble());
        verify(redis).expire(eq("rate:chat:99"), any(Duration.class));

        when(zset.zCard("rate:chat:99")).thenReturn(20L);
        assertThatThrownBy(() -> limiter.checkAndConsume(99L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RATE_LIMITED);
    }

    @Test
    void profanityFilterSupportsMaskingAndRejectModes() {
        CommunicationProperties props = new CommunicationProperties();
        ProfanityFilterService filter = new ProfanityFilterService(props);

        props.setProfanityMode(CommunicationProperties.ProfanityMode.MASK);
        assertThat(filter.filter("Please avoid badword in chat"))
                .isEqualTo("Please avoid ******* in chat");

        props.setProfanityMode(CommunicationProperties.ProfanityMode.REJECT);
        assertThatThrownBy(() -> filter.filter("Do not be a spammer here"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }
}
