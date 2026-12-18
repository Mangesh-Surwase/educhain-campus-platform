package com.educhain.mentorship.job;

import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.mentorship.domain.MentorshipStatus;
import com.educhain.mentorship.entity.Mentorship;
import com.educhain.mentorship.repository.CheckInRepository;
import com.educhain.mentorship.repository.MentorshipRepository;
import com.educhain.mentorship.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Emits {@code mentorship.check_in_due} reminders for active mentorships without a recent weekly check-in.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "educhain.mentorship.check-in-reminder-enabled", havingValue = "true", matchIfMissing = true)
public class CheckInReminderJob {

    private final MentorshipRepository mentorshipRepository;
    private final CheckInRepository checkInRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;

    @Scheduled(cron = "0 0 9 * * *")
    @SchedulerLock(name = "mentorshipCheckInReminder", lockAtMostFor = "PT4M", lockAtLeastFor = "PT30S")
    @Transactional
    public void emitWeeklyCheckInReminders() {
        Instant cutoff = Instant.now().minus(7, ChronoUnit.DAYS);
        List<Mentorship> active = mentorshipRepository.findByStatus(MentorshipStatus.ACTIVE);
        int reminders = 0;
        for (Mentorship mentorship : active) {
            if (mentorship.getStartedAt().isBefore(cutoff)
                    && !checkInRepository.existsByMentorshipIdAndCreatedAtAfter(mentorship.getId(), cutoff)) {
                outboxEventRepository.save(outboxEventFactory.create(
                        "Mentorship",
                        String.valueOf(mentorship.getId()),
                        EventTopics.MENTORSHIP_CHECK_IN_DUE,
                        "mentorship-service",
                        Map.of(
                                "mentorshipId", mentorship.getId(),
                                "mentorId", mentorship.getMentorId(),
                                "menteeId", mentorship.getMenteeId()
                        )
                ));
                reminders++;
            }
        }
        if (reminders > 0) {
            log.info("Queued {} mentorship check-in reminders", reminders);
        }
    }
}
