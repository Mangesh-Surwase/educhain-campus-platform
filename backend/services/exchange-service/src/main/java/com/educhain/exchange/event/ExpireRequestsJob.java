package com.educhain.exchange.event;

import com.educhain.exchange.service.ExchangeRequestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled ShedLock job expiring stale {@code PENDING} exchange requests every 10 minutes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.exchange.expiry-job-enabled", havingValue = "true", matchIfMissing = true)
public class ExpireRequestsJob {

    private final ExchangeRequestService exchangeRequestService;

    @Scheduled(fixedDelay = 600_000)
    @SchedulerLock(name = "expireExchangeRequests", lockAtLeastFor = "PT30S", lockAtMostFor = "PT4M")
    public void run() {
        int expired = exchangeRequestService.expireOverduePendingRequests();
        if (expired > 0) {
            log.info("Expired {} overdue PENDING exchange request(s)", expired);
        }
    }
}
