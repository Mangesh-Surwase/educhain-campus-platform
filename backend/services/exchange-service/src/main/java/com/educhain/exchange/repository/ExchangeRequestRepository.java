package com.educhain.exchange.repository;

import com.educhain.exchange.entity.ExchangeRequest;
import com.educhain.exchange.entity.ExchangeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface ExchangeRequestRepository extends JpaRepository<ExchangeRequest, Long> {

    boolean existsByRequesterIdAndOfferIdAndStatusIn(
            Long requesterId,
            Long offerId,
            Collection<ExchangeStatus> statuses
    );

    long countByRequesterIdAndCreatedAtAfter(Long requesterId, Instant since);

    Page<ExchangeRequest> findByRequesterIdOrderByCreatedAtDesc(Long requesterId, Pageable pageable);

    Page<ExchangeRequest> findByRequesterIdAndStatusOrderByCreatedAtDesc(
            Long requesterId,
            ExchangeStatus status,
            Pageable pageable
    );

    Page<ExchangeRequest> findByProviderIdOrderByCreatedAtDesc(Long providerId, Pageable pageable);

    Page<ExchangeRequest> findByProviderIdAndStatusOrderByCreatedAtDesc(
            Long providerId,
            ExchangeStatus status,
            Pageable pageable
    );

    List<ExchangeRequest> findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(
            ExchangeStatus status,
            Instant threshold
    );

    List<ExchangeRequest> findByRequesterIdOrProviderIdAndStatusIn(
            Long requesterId,
            Long providerId,
            Collection<ExchangeStatus> statuses
    );
}
