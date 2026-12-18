package com.educhain.credit.job;

import com.educhain.credit.service.CreditLedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled ShedLock job verifying every wallet's stored balance matches {@code SUM(ledger_entries.amount)}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.credit.reconciliation-job-enabled", havingValue = "true", matchIfMissing = true)
public class LedgerReconciliationJob {

    private final CreditLedgerService ledgerService;

    @Scheduled(cron = "0 15 * * * *")
    @SchedulerLock(name = "creditLedgerReconciliation", lockAtMostFor = "PT4M", lockAtLeastFor = "PT30S")
    public void run() {
        CreditLedgerService.ReconciliationReport report = ledgerService.reconcileAllWallets();
        if (report.mismatchCount() > 0) {
            log.warn("Credit reconciliation finished: checked={} mismatches={}",
                    report.checkedWallets(), report.mismatchCount());
        } else {
            log.debug("Credit reconciliation passed: checked={} wallets", report.checkedWallets());
        }
    }
}
