package com.educhain.mentorship.repository;

import com.educhain.mentorship.domain.OfficeHourBookingStatus;
import com.educhain.mentorship.entity.OfficeHourBooking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface OfficeHourBookingRepository extends JpaRepository<OfficeHourBooking, Long> {

    boolean existsBySlotIdAndStudentIdAndBookingDateAndStatus(
            Long slotId, Long studentId, LocalDate bookingDate, OfficeHourBookingStatus status);

    List<OfficeHourBooking> findByStudentIdOrderByCreatedAtDesc(Long studentId);
}
