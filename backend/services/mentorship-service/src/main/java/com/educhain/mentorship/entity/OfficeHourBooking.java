package com.educhain.mentorship.entity;

import com.educhain.mentorship.domain.OfficeHourBookingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "office_hour_bookings")
@Getter
@Setter
@NoArgsConstructor
public class OfficeHourBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slot_id", nullable = false)
    private Long slotId;

    @Column(name = "mentor_id", nullable = false)
    private Long mentorId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "booking_date", nullable = false)
    private LocalDate bookingDate;

    @Column(name = "topic_note", length = 500)
    private String topicNote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private OfficeHourBookingStatus status = OfficeHourBookingStatus.BOOKED;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
