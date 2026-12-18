package com.educhain.session.event;

import com.educhain.session.service.SessionLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Scheduled ShedLock job auto-completing uncontested {@code AWAITING_CONFIRMATION} sessions after 24 hours.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.session.auto-complete-job-enabled", havingValue = "true", matchIfMissing = true)
public class AutoCompleteJob {

    private final SessionLifecycleService lifecycleService;

    @Scheduled(fixedDelay = 900_000)
    @SchedulerLock(name = "autoCompleteSessions", lockAtLeastFor = "PT30S", lockAtMostFor = "PT4M")
    public void run() {
        int count = lifecycleService.autoCompleteSessions(Instant.now());
        if (count > 0) {
            log.info("AutoCompleteJob completed {} session(s)", count);
        }
    }
}
