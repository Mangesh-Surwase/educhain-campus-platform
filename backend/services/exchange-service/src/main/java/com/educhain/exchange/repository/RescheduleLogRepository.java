package com.educhain.exchange.repository;

import com.educhain.exchange.entity.RescheduleLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RescheduleLogRepository extends JpaRepository<RescheduleLog, Long> {

    List<RescheduleLog> findByBookingIdOrderByCreatedAtAsc(Long bookingId);
}
