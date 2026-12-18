package com.educhain.mentorship.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.mentorship.client.SessionGatewayPort;
import com.educhain.mentorship.client.UserGatewayPort;
import com.educhain.mentorship.config.MentorshipProperties;
import com.educhain.mentorship.domain.OfficeHourBookingStatus;
import com.educhain.mentorship.dto.BookOfficeHourRequest;
import com.educhain.mentorship.dto.CreateOfficeHourRequest;
import com.educhain.mentorship.dto.OfficeHourBookingDto;
import com.educhain.mentorship.dto.OfficeHourSlotDto;
import com.educhain.mentorship.entity.OfficeHourBooking;
import com.educhain.mentorship.entity.OfficeHourSlot;
import com.educhain.mentorship.repository.MentorProfileRepository;
import com.educhain.mentorship.repository.OfficeHourBookingRepository;
import com.educhain.mentorship.repository.OfficeHourSlotRepository;
import com.educhain.mentorship.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

/**
 * Manages mentor office hour slots and zero-credit student bookings.
 */
@Service
@RequiredArgsConstructor
public class OfficeHourService {

    private static final int OFFICE_HOUR_POINTS = 5;
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final OfficeHourSlotRepository slotRepository;
    private final OfficeHourBookingRepository bookingRepository;
    private final MentorProfileRepository profileRepository;
    private final SessionGatewayPort sessionGateway;
    private final UserGatewayPort userGateway;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final MentorshipProperties properties;

    @Transactional
    public OfficeHourSlotDto createSlot(Long mentorId, CreateOfficeHourRequest request) {
        if (!profileRepository.existsById(mentorId)) {
            throw new BusinessException(ErrorCode.MENTOR_NOT_APPROVED, "Approved mentor profile required");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "End time must be after start time");
        }
        if ((request.weekday() == null || request.weekday().isBlank()) && request.specificDate() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Either weekday or specificDate must be provided");
        }

        OfficeHourSlot slot = new OfficeHourSlot();
        slot.setTenantId(properties.getDefaultTenantId());
        slot.setMentorId(mentorId);
        slot.setWeekday(request.weekday() != null && !request.weekday().isBlank() ? request.weekday().trim().toUpperCase() : null);
        slot.setSpecificDate(request.specificDate());
        slot.setStartTime(request.startTime());
        slot.setEndTime(request.endTime());
        slot.setCapacity(request.capacity());
        slot.setBookedCount(0);
        slot.setMode(request.mode());
        slot.setTopic(request.topic().trim());
        slot.setRecurring(request.recurring());
        slot.setActive(true);
        slot.setCreatedAt(Instant.now());

        return toSlotDto(slotRepository.save(slot));
    }

    @Transactional(readOnly = true)
    public List<OfficeHourSlotDto> listSlots(Long mentorId) {
        List<OfficeHourSlot> slots = mentorId != null
                ? slotRepository.findByMentorIdAndActiveTrueOrderByCreatedAtDesc(mentorId)
                : slotRepository.findByActiveTrueOrderByCreatedAtDesc();
        return slots.stream().map(this::toSlotDto).toList();
    }

    @Transactional
    public void deleteSlot(Long slotId, Long mentorId) {
        OfficeHourSlot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Office hour slot not found"));
        if (!slot.getMentorId().equals(mentorId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the owning mentor can delete this office hour slot");
        }
        slot.setActive(false);
        slotRepository.save(slot);
    }

    @Transactional
    public OfficeHourBookingDto bookSlot(Long slotId, Long studentId, BookOfficeHourRequest request) {
        OfficeHourSlot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Office hour slot not found"));

        if (!slot.isActive()) {
            throw new BusinessException(ErrorCode.SLOT_UNAVAILABLE, "Office hour slot is inactive");
        }
        if (slot.getMentorId().equals(studentId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Cannot book your own office hour slot");
        }
        if (slot.getBookedCount() >= slot.getCapacity()) {
            throw new BusinessException(ErrorCode.SLOT_UNAVAILABLE, "Office hour slot is already at full capacity");
        }

        LocalDate bookingDate = request != null && request.bookingDate() != null
                ? request.bookingDate()
                : (slot.getSpecificDate() != null ? slot.getSpecificDate() : LocalDate.now(IST));

        if (bookingRepository.existsBySlotIdAndStudentIdAndBookingDateAndStatus(
                slotId, studentId, bookingDate, OfficeHourBookingStatus.BOOKED)) {
            throw new BusinessException(ErrorCode.CONFLICT, "You have already booked this office hour slot");
        }

        Instant startInstant = ZonedDateTime.of(bookingDate, slot.getStartTime(), IST).toInstant();
        Instant endInstant = ZonedDateTime.of(bookingDate, slot.getEndTime(), IST).toInstant();
        Long sessionId = sessionGateway.provisionOfficeHourRoom(
                slot.getMentorId(), studentId, startInstant, endInstant, slot.getTopic()
        ).orElse(null);

        Instant now = Instant.now();
        slot.setBookedCount(slot.getBookedCount() + 1);
        slotRepository.save(slot);

        OfficeHourBooking booking = new OfficeHourBooking();
        booking.setSlotId(slotId);
        booking.setMentorId(slot.getMentorId());
        booking.setStudentId(studentId);
        booking.setBookingDate(bookingDate);
        booking.setTopicNote(request != null && request.topicNote() != null ? request.topicNote().trim() : null);
        booking.setStatus(OfficeHourBookingStatus.BOOKED);
        booking.setSessionId(sessionId);
        booking.setCreatedAt(now);
        OfficeHourBooking saved = bookingRepository.save(booking);

        profileRepository.findById(slot.getMentorId()).ifPresent(profile -> {
            profile.setMentorPoints(profile.getMentorPoints() + OFFICE_HOUR_POINTS);
            profile.setUpdatedAt(now);
            profileRepository.save(profile);
        });

        outboxEventRepository.save(outboxEventFactory.create(
                "OfficeHourBooking",
                String.valueOf(saved.getId()),
                EventTopics.MENTORSHIP_OFFICE_HOUR_BOOKED,
                "mentorship-service",
                Map.of(
                        "bookingId", saved.getId(),
                        "slotId", slot.getId(),
                        "mentorId", slot.getMentorId(),
                        "studentId", studentId,
                        "topic", slot.getTopic(),
                        "sessionId", sessionId != null ? sessionId : 0L
                )
        ));

        return toBookingDto(saved);
    }

    @Transactional(readOnly = true)
    public List<OfficeHourBookingDto> myBookings(Long studentId) {
        return bookingRepository.findByStudentIdOrderByCreatedAtDesc(studentId).stream()
                .map(this::toBookingDto)
                .toList();
    }

    private OfficeHourSlotDto toSlotDto(OfficeHourSlot slot) {
        return new OfficeHourSlotDto(
                slot.getId(),
                slot.getMentorId(),
                resolveName(slot.getMentorId(), "Senior Mentor"),
                slot.getWeekday(),
                slot.getSpecificDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getCapacity(),
                slot.getBookedCount(),
                slot.getMode(),
                slot.getTopic(),
                slot.isRecurring(),
                slot.isActive(),
                slot.getCreatedAt()
        );
    }

    private OfficeHourBookingDto toBookingDto(OfficeHourBooking b) {
        return new OfficeHourBookingDto(
                b.getId(),
                b.getSlotId(),
                b.getMentorId(),
                resolveName(b.getMentorId(), "Senior Mentor"),
                b.getStudentId(),
                resolveName(b.getStudentId(), "Campus Student"),
                b.getBookingDate(),
                b.getTopicNote(),
                b.getStatus(),
                b.getSessionId(),
                b.getCreatedAt()
        );
    }

    private String resolveName(Long userId, String fallback) {
        return userGateway.getUserSummary(userId)
                .map(UserGatewayPort.UserSummary::fullName)
                .filter(name -> !name.isBlank())
                .orElse(fallback);
    }
}
