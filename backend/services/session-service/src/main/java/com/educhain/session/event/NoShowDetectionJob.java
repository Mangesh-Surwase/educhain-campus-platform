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
 * Scheduled ShedLock job detecting missed session joins 10 minutes past scheduled start.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.session.no-show-job-enabled", havingValue = "true", matchIfMissing = true)
public class NoShowDetectionJob {

    private final SessionLifecycleService lifecycleService;

    @Scheduled(fixedDelay = 120_000)
    @SchedulerLock(name = "detectSessionNoShows", lockAtLeastFor = "PT20S", lockAtMostFor = "PT4M")
    public void run() {
        int count = lifecycleService.detectNoShows(Instant.now());
        if (count > 0) {
            log.info("NoShowDetectionJob marked {} missed session(s)", count);
        }
    }
}
