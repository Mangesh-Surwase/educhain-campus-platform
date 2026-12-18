package com.educhain.skill.client;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.skill.config.SkillProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;

/**
 * HTTP client calling {@code user-service} {@code /internal/**} endpoints with Caffeine caching.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RestInternalUserClient implements UserSummaryPort {

    private static final String SERVICE_NAME = "skill-service";

    private final RestClient.Builder restClientBuilder;
    private final InternalServiceTokenService internalTokenService;
    private final SkillProperties properties;

    private RestClient restClient;
    private Cache<Long, InternalUserSummaryDto> summaryCache;
    private Cache<String, String> urlCache;

    private record PresignedUrlDto(String fileId, String url) {
    }

    @PostConstruct
    void init() {
        this.restClient = restClientBuilder
                .baseUrl(properties.getUserServiceUrl())
                .build();
        long cacheMinutes = Math.max(1, properties.getUserCacheMinutes());
        this.summaryCache = Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(Duration.ofMinutes(cacheMinutes))
                .build();
        this.urlCache = Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(Duration.ofMinutes(4))
                .build();
    }

    @Override
    public InternalUserSummaryDto getUserSummary(Long userId) {
        InternalUserSummaryDto cached = summaryCache.getIfPresent(userId);
        if (cached != null) {
            return cached;
        }
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            InternalUserSummaryDto fetched = restClient.get()
                    .uri("/internal/users/{id}/summary", userId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(InternalUserSummaryDto.class);
            if (fetched == null) {
                throw BusinessException.notFound("User profile not found for userId=" + userId);
            }
            if (fetched.onboardingCompleted()) {
                // Only cache completed onboarding long-term; incomplete users may complete onboarding immediately
                summaryCache.put(userId, fetched);
            }
            return fetched;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed calling user-service internal summary for userId={}: {}", userId, ex.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Unable to verify user profile status right now");
        }
    }

    @Override
    public boolean isBlocked(Long userA, Long userB) {
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            Boolean result = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/internal/users/blocked-check")
                            .queryParam("userA", userA)
                            .queryParam("userB", userB)
                            .build())
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(Boolean.class);
            return Boolean.TRUE.equals(result);
        } catch (Exception ex) {
            log.warn("Failed blocked-check call for users {}/{}: {}", userA, userB, ex.getMessage());
            return false;
        }
    }

    @Override
    public InternalAvailabilityDto getUserAvailability(Long userId) {
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            InternalAvailabilityDto body = restClient.get()
                    .uri("/internal/users/{id}/availability", userId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(InternalAvailabilityDto.class);
            return body != null ? body : new InternalAvailabilityDto(List.of());
        } catch (Exception ex) {
            log.debug("Unable to fetch availability for userId={}: {}", userId, ex.getMessage());
            return new InternalAvailabilityDto(List.of());
        }
    }

    @Override
    public String resolvePresignedFileUrl(String fileId) {
        if (fileId == null || fileId.isBlank()) {
            return null;
        }
        String cached = urlCache.getIfPresent(fileId);
        if (cached != null) {
            return cached;
        }
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            PresignedUrlDto body = restClient.get()
                    .uri("/internal/users/files/{fileId}/url", fileId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(PresignedUrlDto.class);
            if (body != null && body.url() != null) {
                urlCache.put(fileId, body.url());
                return body.url();
            }
            return null;
        } catch (Exception ex) {
            log.debug("Unable to resolve pre-signed URL for fileId={}: {}", fileId, ex.getMessage());
            return null;
        }
    }
}
