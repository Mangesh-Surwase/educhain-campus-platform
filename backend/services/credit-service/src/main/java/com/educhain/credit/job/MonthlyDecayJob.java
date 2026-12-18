package com.educhain.credit.job;

import com.educhain.credit.service.CreditLedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled ShedLock job applying Section 14.2 monthly 5% decay on balances above 100 Cr.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.credit.decay-job-enabled", havingValue = "true", matchIfMissing = true)
public class MonthlyDecayJob {

    private final CreditLedgerService ledgerService;

    @Scheduled(cron = "0 5 0 1 * *")
    @SchedulerLock(name = "creditMonthlyDecay", lockAtMostFor = "PT4M", lockAtLeastFor = "PT30S")
    public void run() {
        int decayed = ledgerService.applyMonthlyDecay();
        if (decayed > 0) {
            log.info("Monthly credit decay applied to {} wallets above 100 Cr", decayed);
        }
    }
}
