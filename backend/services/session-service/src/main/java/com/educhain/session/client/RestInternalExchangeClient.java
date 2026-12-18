package com.educhain.session.client;

import com.educhain.common.security.filter.InternalAuthFilter;
import com.educhain.common.security.jwt.InternalServiceTokenService;
import com.educhain.session.config.SessionProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * HTTP client calling {@code exchange-service} {@code /internal/schedule/bookings/{id}} with signed internal JWTs.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RestInternalExchangeClient implements ExchangeGatewayPort {

    private static final String SERVICE_NAME = "session-service";

    private final RestClient.Builder restClientBuilder;
    private final InternalServiceTokenService internalTokenService;
    private final SessionProperties properties;

    private RestClient restClient;

    @PostConstruct
    void init() {
        this.restClient = restClientBuilder
                .baseUrl(properties.getExchangeServiceUrl())
                .build();
    }

    @Override
    public Optional<InternalBookingSnapshotDto> getBooking(Long bookingId) {
        if (bookingId == null) {
            return Optional.empty();
        }
        try {
            String token = internalTokenService.issueToken(SERVICE_NAME);
            InternalBookingSnapshotDto snapshot = restClient.get()
                    .uri("/internal/schedule/bookings/{id}", bookingId)
                    .header(InternalAuthFilter.INTERNAL_HEADER, token)
                    .retrieve()
                    .body(InternalBookingSnapshotDto.class);
            return Optional.ofNullable(snapshot);
        } catch (Exception ex) {
            log.debug("Unable to fetch booking snapshot for bookingId={}: {}", bookingId, ex.getMessage());
            return Optional.empty();
        }
    }
}
