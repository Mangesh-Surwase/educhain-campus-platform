package com.educhain.exchange.event;

import com.educhain.exchange.service.SchedulingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled ShedLock job dispatching {@code H24}, {@code H1}, and {@code M10} booking reminders.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.exchange.reminder-job-enabled", havingValue = "true", matchIfMissing = true)
public class ReminderDispatchJob {

    private final SchedulingService schedulingService;

    @Scheduled(fixedDelay = 60_000)
    @SchedulerLock(name = "dispatchScheduleReminders", lockAtLeastFor = "PT15S", lockAtMostFor = "PT2M")
    public void run() {
        int dispatched = schedulingService.dispatchDueReminders();
        if (dispatched > 0) {
            log.info("Dispatched {} due booking reminder(s)", dispatched);
        }
    }
}
