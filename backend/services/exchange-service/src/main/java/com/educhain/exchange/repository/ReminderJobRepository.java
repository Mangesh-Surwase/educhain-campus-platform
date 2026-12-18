package com.educhain.exchange.repository;

import com.educhain.exchange.entity.ReminderJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ReminderJobRepository extends JpaRepository<ReminderJob, Long> {

    List<ReminderJob> findTop100BySentAtIsNullAndRemindAtBeforeOrderByRemindAtAsc(Instant now);

    void deleteByBookingIdAndSentAtIsNull(Long bookingId);
}
