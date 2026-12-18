package com.educhain.exchange.client;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.exchange.config.ExchangeProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * HTTP client calling {@code skill-service} {@code /internal/skills/offers/{id}} with signed internal JWTs.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RestInternalSkillClient implements SkillCatalogPort {

    private static final String SERVICE_NAME = "exchange-service";

    private final RestClient.Builder restClientBuilder;
    private final InternalServiceTokenService internalTokenService;
    private final ExchangeProperties properties;

    private RestClient restClient;
    private Cache<Long, SkillOfferSnapshotDto> offerCache;

    @PostConstruct
    void init() {
        this.restClient = restClientBuilder
                .baseUrl(properties.getSkillServiceUrl())
                .build();
        long cacheMinutes = Math.max(1, properties.getCacheMinutes());
        this.offerCache = Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(Duration.ofMinutes(cacheMinutes))
                .build();
    }

    @Override
    public SkillOfferSnapshotDto getOfferSnapshot(Long offerId) {
        SkillOfferSnapshotDto cached = offerCache.getIfPresent(offerId);
        if (cached != null) {
            return cached;
        }
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            SkillOfferSnapshotDto fetched = restClient.get()
                    .uri("/internal/skills/offers/{id}", offerId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(SkillOfferSnapshotDto.class);
            if (fetched == null) {
                throw BusinessException.notFound("Skill offer not found for offerId=" + offerId);
            }
            if ("ACTIVE".equalsIgnoreCase(fetched.status())) {
                offerCache.put(offerId, fetched);
            }
            return fetched;
        } catch (HttpClientErrorException.NotFound ex) {
            throw BusinessException.notFound("Skill offer not found for offerId=" + offerId);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed calling skill-service offer snapshot for offerId={}: {}", offerId, ex.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Unable to validate skill offer right now");
        }
    }
}
