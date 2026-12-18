package com.educhain.exchange.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.common.events.payload.DomainPayloads;
import com.educhain.exchange.client.SkillCatalogPort;
import com.educhain.exchange.client.SkillOfferSnapshotDto;
import com.educhain.exchange.client.UserGatewayPort;
import com.educhain.exchange.dto.BookingDto;
import com.educhain.exchange.dto.BookingInternalDto;
import com.educhain.exchange.dto.ProposeSlotsRequest;
import com.educhain.exchange.dto.ReasonRequest;
import com.educhain.exchange.dto.RescheduleBookingRequest;
import com.educhain.exchange.dto.SlotProposalDto;
import com.educhain.exchange.entity.Booking;
import com.educhain.exchange.entity.BookingStatus;
import com.educhain.exchange.entity.DeliveryMode;
import com.educhain.exchange.entity.ExchangeRequest;
import com.educhain.exchange.entity.ExchangeStatus;
import com.educhain.exchange.entity.ExchangeStatusHistory;
import com.educhain.exchange.entity.MeetingType;
import com.educhain.exchange.entity.ReminderJob;
import com.educhain.exchange.entity.ReminderType;
import com.educhain.exchange.entity.RescheduleLog;
import com.educhain.exchange.entity.SlotProposal;
import com.educhain.exchange.entity.SlotProposalStatus;
import com.educhain.exchange.repository.BookingLockRepository;
import com.educhain.exchange.repository.BookingRepository;
import com.educhain.exchange.repository.ExchangeRequestRepository;
import com.educhain.exchange.repository.ExchangeStatusHistoryRepository;
import com.educhain.exchange.repository.OutboxEventRepository;
import com.educhain.exchange.repository.ReminderJobRepository;
import com.educhain.exchange.repository.RescheduleLogRepository;
import com.educhain.exchange.repository.SlotProposalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Manages conflict-locked slot confirmations, bookings, rescheduling, cancellation, reminders, and ICS invites.
 */
@Service
@RequiredArgsConstructor
public class SchedulingService {

    private static final int MAX_RESCHEDULES = 2;
    private static final long LATE_CANCEL_HOURS = 2L;
    private static final long MIN_LEAD_HOURS = 1L;

    private final ExchangeRequestRepository requestRepository;
    private final ExchangeStatusHistoryRepository historyRepository;
    private final SlotProposalRepository slotProposalRepository;
    private final BookingLockRepository bookingLockRepository;
    private final BookingRepository bookingRepository;
    private final RescheduleLogRepository rescheduleLogRepository;
    private final ReminderJobRepository reminderJobRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;
    private final ExchangeStateMachine stateMachine;
    private final UserGatewayPort userGatewayPort;
    private final SkillCatalogPort skillCatalogPort;
    private final IcsCalendarFormatter icsFormatter;

    /**
     * Proposes 1–5 meeting windows on an accepted exchange request.
     */
    @Transactional
    public List<SlotProposalDto> proposeSlots(Long actorId, ProposeSlotsRequest body) {
        ExchangeRequest req = requestRepository.findById(body.requestId())
                .orElseThrow(() -> BusinessException.notFound("Exchange request not found"));
        requireParticipant(req, actorId);

        if (req.getStatus() != ExchangeStatus.ACCEPTED) {
            throw BusinessException.conflict("Slot proposals require an ACCEPTED exchange request");
        }

        Instant now = Instant.now();
        List<SlotProposalDto> created = new ArrayList<>();
        for (ProposeSlotsRequest.SlotCandidate candidate : body.slots()) {
            validateFutureSlot(candidate.startAt(), candidate.endAt(), now);

            SlotProposal sp = new SlotProposal();
            sp.setRequestId(req.getId());
            sp.setProposerId(actorId);
            sp.setStartAt(candidate.startAt());
            sp.setEndAt(candidate.endAt());
            sp.setMode(candidate.mode() != null ? candidate.mode() : DeliveryMode.ONLINE);
            sp.setStatus(SlotProposalStatus.PROPOSED);
            sp.setCreatedAt(now);
            SlotProposal saved = slotProposalRepository.save(sp);
            created.add(new SlotProposalDto(
                    saved.getId(), saved.getRequestId(), saved.getProposerId(),
                    saved.getStartAt(), saved.getEndAt(), saved.getMode(),
                    saved.getStatus(), saved.getCreatedAt()
            ));
        }
        return created;
    }

    /**
     * Confirms a proposed slot under dual pessimistic locks, prevents booking overlaps, and emits {@code schedule.slot_confirmed}.
     */
    @Transactional
    public BookingDto acceptProposal(Long actorId, Long proposalId) {
        SlotProposal proposal = slotProposalRepository.findById(proposalId)
                .orElseThrow(() -> BusinessException.notFound("Slot proposal not found"));
        ExchangeRequest req = requestRepository.findById(proposal.getRequestId())
                .orElseThrow(() -> BusinessException.notFound("Exchange request not found"));
        requireParticipant(req, actorId);

        if (Objects.equals(proposal.getProposerId(), actorId)) {
            throw BusinessException.forbidden("The other participant must confirm the proposed slot");
        }
        if (proposal.getStatus() != SlotProposalStatus.PROPOSED) {
            throw BusinessException.conflict("Slot proposal is no longer pending confirmation");
        }
        stateMachine.assertTransition(req.getStatus(), ExchangeStatus.SCHEDULED, "schedule");

        Instant now = Instant.now();
        validateFutureSlot(proposal.getStartAt(), proposal.getEndAt(), now);

        acquireDualUserLock(req.getProviderId(), req.getRequesterId(), now);
        assertNoOverlap(req.getProviderId(), req.getRequesterId(), proposal.getStartAt(), proposal.getEndAt(), null);

        List<SlotProposal> siblings = slotProposalRepository.findByRequestIdOrderByStartAtAsc(req.getId());
        for (SlotProposal sibling : siblings) {
            sibling.setStatus(Objects.equals(sibling.getId(), proposal.getId())
                    ? SlotProposalStatus.ACCEPTED
                    : SlotProposalStatus.REJECTED);
        }
        slotProposalRepository.saveAll(siblings);

        Booking booking = new Booking();
        booking.setTenantId(req.getTenantId());
        booking.setRequestId(req.getId());
        booking.setTeacherId(req.getProviderId());
        booking.setLearnerId(req.getRequesterId());
        booking.setStartAt(proposal.getStartAt());
        booking.setEndAt(proposal.getEndAt());
        booking.setMode(proposal.getMode());
        booking.setMeetingType(MeetingType.PEER);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setCreatedAt(now);
        booking.setUpdatedAt(now);
        Booking savedBooking = bookingRepository.save(booking);

        req.setStatus(ExchangeStatus.SCHEDULED);
        req.setScheduledAt(proposal.getStartAt());
        req.setUpdatedAt(now);
        requestRepository.save(req);

        recordHistory(req.getId(), ExchangeStatus.ACCEPTED, ExchangeStatus.SCHEDULED, actorId,
                "Confirmed slot " + proposal.getStartAt() + " – " + proposal.getEndAt(), now);

        scheduleRemindersForBooking(savedBooking.getId(), savedBooking.getStartAt(), now);

        saveOutbox("Booking", savedBooking.getId(), EventTopics.SCHEDULE_SLOT_CONFIRMED,
                new DomainPayloads.ScheduleSlotConfirmedPayload(
                        savedBooking.getId(),
                        req.getId(),
                        savedBooking.getTeacherId(),
                        savedBooking.getLearnerId(),
                        savedBooking.getStartAt(),
                        savedBooking.getEndAt(),
                        savedBooking.getMeetingType().name()
                ));

        return toBookingDto(savedBooking, req);
    }

    /**
     * Reschedules a confirmed booking under pessimistic conflict locking (maximum 2 reschedules per booking).
     */
    @Transactional
    public BookingDto rescheduleBooking(Long actorId, Long bookingId, RescheduleBookingRequest body) {
        Booking booking = loadBooking(bookingId);
        requireBookingParticipant(booking, actorId);

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw BusinessException.conflict("Only CONFIRMED bookings can be rescheduled");
        }
        if (booking.getRescheduleCount() >= MAX_RESCHEDULES) {
            throw BusinessException.conflict("Maximum " + MAX_RESCHEDULES + " reschedules allowed per booking");
        }

        Instant now = Instant.now();
        validateFutureSlot(body.startAt(), body.endAt(), now);

        acquireDualUserLock(booking.getTeacherId(), booking.getLearnerId(), now);
        assertNoOverlap(booking.getTeacherId(), booking.getLearnerId(), body.startAt(), body.endAt(), booking.getId());

        RescheduleLog log = new RescheduleLog();
        log.setBookingId(booking.getId());
        log.setOldStart(booking.getStartAt());
        log.setOldEnd(booking.getEndAt());
        log.setNewStart(body.startAt());
        log.setNewEnd(body.endAt());
        log.setByUserId(actorId);
        log.setReason(trimToNull(body.reason()));
        log.setCreatedAt(now);
        rescheduleLogRepository.save(log);

        booking.setStartAt(body.startAt());
        booking.setEndAt(body.endAt());
        if (body.mode() != null) {
            booking.setMode(body.mode());
        }
        booking.setRescheduleCount(booking.getRescheduleCount() + 1);
        booking.setUpdatedAt(now);
        Booking updatedBooking = bookingRepository.save(booking);

        ExchangeRequest req = requestRepository.findById(booking.getRequestId())
                .orElseThrow(() -> BusinessException.notFound("Linked exchange request not found"));
        req.setScheduledAt(body.startAt());
        req.setUpdatedAt(now);
        requestRepository.save(req);

        recordHistory(req.getId(), ExchangeStatus.SCHEDULED, ExchangeStatus.SCHEDULED, actorId,
                "Rescheduled (#" + updatedBooking.getRescheduleCount() + ") to " + body.startAt(), now);

        reminderJobRepository.deleteByBookingIdAndSentAtIsNull(booking.getId());
        scheduleRemindersForBooking(booking.getId(), body.startAt(), now);

        saveOutbox("Booking", booking.getId(), EventTopics.SCHEDULE_RESCHEDULED, Map.of(
                "bookingId", booking.getId(),
                "requestId", req.getId(),
                "teacherId", booking.getTeacherId(),
                "learnerId", booking.getLearnerId(),
                "newStartAt", body.startAt().toString(),
                "newEndAt", body.endAt().toString(),
                "byUserId", actorId
        ));

        return toBookingDto(updatedBooking, req);
    }

    /**
     * Cancels a confirmed booking, enforces the 2-hour cancellation policy flag, and updates the linked request.
     */
    @Transactional
    public BookingDto cancelBooking(Long actorId, Long bookingId, ReasonRequest body) {
        Booking booking = loadBooking(bookingId);
        requireBookingParticipant(booking, actorId);

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw BusinessException.conflict("Booking is already " + booking.getStatus());
        }

        Instant now = Instant.now();
        boolean lateCancellation = now.isAfter(booking.getStartAt().minus(LATE_CANCEL_HOURS, ChronoUnit.HOURS));
        String reason = body != null ? trimToNull(body.reason()) : null;

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setUpdatedAt(now);
        Booking savedBooking = bookingRepository.save(booking);

        reminderJobRepository.deleteByBookingIdAndSentAtIsNull(booking.getId());

        ExchangeRequest req = requestRepository.findById(booking.getRequestId()).orElse(null);
        if (req != null && req.getStatus() == ExchangeStatus.SCHEDULED) {
            stateMachine.assertTransition(ExchangeStatus.SCHEDULED, ExchangeStatus.CANCELLED, "cancel");
            req.setStatus(ExchangeStatus.CANCELLED);
            req.setUpdatedAt(now);
            requestRepository.save(req);

            String note = (lateCancellation ? "[LATE_CANCEL <2h] " : "")
                    + (reason != null ? reason : "Booking cancelled");
            recordHistory(req.getId(), ExchangeStatus.SCHEDULED, ExchangeStatus.CANCELLED, actorId, note, now);

            saveOutbox("ExchangeRequest", req.getId(), EventTopics.EXCHANGE_CANCELLED, Map.of(
                    "requestId", req.getId(),
                    "actorId", actorId,
                    "requesterId", req.getRequesterId(),
                    "providerId", req.getProviderId(),
                    "previousStatus", ExchangeStatus.SCHEDULED.name(),
                    "lateCancellation", lateCancellation
            ));
        }

        saveOutbox("Booking", booking.getId(), EventTopics.SCHEDULE_CANCELLED, Map.of(
                "bookingId", booking.getId(),
                "requestId", booking.getRequestId(),
                "actorId", actorId,
                "teacherId", booking.getTeacherId(),
                "learnerId", booking.getLearnerId(),
                "lateCancellation", lateCancellation,
                "reason", reason != null ? reason : ""
        ));

        return toBookingDto(savedBooking, req);
    }

    /**
     * Lists bookings for the current user within an optional time range (defaults to -7d..+30d).
     */
    @Transactional(readOnly = true)
    public List<BookingDto> listMyBookings(Long userId, Instant from, Instant to) {
        Instant now = Instant.now();
        Instant effectiveFrom = from != null ? from : now.minus(7, ChronoUnit.DAYS);
        Instant effectiveTo = to != null ? to : now.plus(30, ChronoUnit.DAYS);
        return bookingRepository.findAllForUserInRange(userId, effectiveFrom, effectiveTo)
                .stream()
                .map(b -> toBookingDto(b, requestRepository.findById(b.getRequestId()).orElse(null)))
                .toList();
    }

    /**
     * Builds an RFC 5545 {@code .ics} calendar invite for a participant's booking.
     */
    @Transactional(readOnly = true)
    public String buildIcsForBooking(Long actorId, Long bookingId) {
        Booking booking = loadBooking(bookingId);
        requireBookingParticipant(booking, actorId);

        ExchangeRequest req = requestRepository.findById(booking.getRequestId()).orElse(null);
        String title = resolveOfferTitle(req);
        String teacherName = resolveUserName(booking.getTeacherId());
        String learnerName = resolveUserName(booking.getLearnerId());
        String summary = "EduChain: " + title;
        return icsFormatter.formatBooking(
                booking, summary, teacherName, learnerName, req != null ? req.getAgenda() : null);
    }

    /**
     * Creates an immediate {@code OFFICE_HOUR} booking from a mentorship event.
     */
    @Transactional
    public void createOfficeHourBookingIfAbsent(
            Long requestId,
            Long mentorId,
            Long studentId,
            Instant startAt,
            Instant endAt
    ) {
        if (bookingRepository.findByRequestIdAndStatus(requestId, BookingStatus.CONFIRMED).isPresent()) {
            return;
        }
        Instant now = Instant.now();
        acquireDualUserLock(mentorId, studentId, now);
        assertNoOverlap(mentorId, studentId, startAt, endAt, null);

        Booking booking = new Booking();
        booking.setTenantId(1L);
        booking.setRequestId(requestId);
        booking.setTeacherId(mentorId);
        booking.setLearnerId(studentId);
        booking.setStartAt(startAt);
        booking.setEndAt(endAt);
        booking.setMode(DeliveryMode.ONLINE);
        booking.setMeetingType(MeetingType.OFFICE_HOUR);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setCreatedAt(now);
        booking.setUpdatedAt(now);
        Booking saved = bookingRepository.save(booking);
        scheduleRemindersForBooking(saved.getId(), startAt, now);

        saveOutbox("Booking", saved.getId(), EventTopics.SCHEDULE_SLOT_CONFIRMED,
                new DomainPayloads.ScheduleSlotConfirmedPayload(
                        saved.getId(), requestId, mentorId, studentId, startAt, endAt, MeetingType.OFFICE_HOUR.name()
                ));
    }

    /**
     * Internal booking snapshot used by {@code session-service} (Phase 5).
     */
    @Transactional(readOnly = true)
    public BookingInternalDto getInternalBooking(Long bookingId) {
        Booking booking = loadBooking(bookingId);
        ExchangeRequest req = requestRepository.findById(booking.getRequestId()).orElse(null);
        return new BookingInternalDto(
                booking.getId(),
                booking.getRequestId(),
                booking.getTeacherId(),
                booking.getLearnerId(),
                booking.getStartAt(),
                booking.getEndAt(),
                booking.getMode(),
                booking.getMeetingType(),
                booking.getStatus(),
                req != null ? req.getAgenda() : null,
                req != null ? req.getPrepLinksJson() : null
        );
    }

    /**
     * Dispatches overdue {@code H24}, {@code H1}, and {@code M10} booking reminders.
     */
    @Transactional
    public int dispatchDueReminders() {
        Instant now = Instant.now();
        List<ReminderJob> due = reminderJobRepository
                .findTop100BySentAtIsNullAndRemindAtBeforeOrderByRemindAtAsc(now);
        int sent = 0;
        for (ReminderJob job : due) {
            Booking booking = bookingRepository.findById(job.getBookingId()).orElse(null);
            job.setSentAt(now);
            reminderJobRepository.save(job);
            if (booking != null && booking.getStatus() == BookingStatus.CONFIRMED) {
                saveOutbox("Booking", booking.getId(), EventTopics.SCHEDULE_REMINDER_DUE, Map.of(
                        "reminderId", job.getId(),
                        "bookingId", booking.getId(),
                        "requestId", booking.getRequestId(),
                        "teacherId", booking.getTeacherId(),
                        "learnerId", booking.getLearnerId(),
                        "reminderType", job.getType().name(),
                        "startAt", booking.getStartAt().toString()
                ));
                sent++;
            }
        }
        return sent;
    }

    private void acquireDualUserLock(Long userA, Long userB, Instant now) {
        long first = Math.min(userA, userB);
        long second = Math.max(userA, userB);
        bookingLockRepository.insertIgnore(first, now);
        bookingLockRepository.findByUserIdForUpdate(first);
        if (second != first) {
            bookingLockRepository.insertIgnore(second, now);
            bookingLockRepository.findByUserIdForUpdate(second);
        }
    }

    private void assertNoOverlap(
            Long teacherId,
            Long learnerId,
            Instant startAt,
            Instant endAt,
            Long excludeBookingId
    ) {
        Instant windowStart = startAt.minus(FreeSlotService.BUFFER_MINUTES, ChronoUnit.MINUTES);
        Instant windowEnd = endAt.plus(FreeSlotService.BUFFER_MINUTES, ChronoUnit.MINUTES);

        if (bookingRepository.existsOverlappingBooking(teacherId, windowStart, windowEnd, excludeBookingId)
                || bookingRepository.existsOverlappingBooking(learnerId, windowStart, windowEnd, excludeBookingId)) {
            throw new BusinessException(
                    ErrorCode.SLOT_UNAVAILABLE,
                    "Selected time slot conflicts with an existing confirmed session or 10-minute buffer"
            );
        }
    }

    private void validateFutureSlot(Instant startAt, Instant endAt, Instant now) {
        if (!endAt.isAfter(startAt)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Slot endAt must be after startAt");
        }
        if (startAt.isBefore(now.plus(MIN_LEAD_HOURS, ChronoUnit.HOURS))) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Sessions must be scheduled at least 1 hour in advance"
            );
        }
        long minutes = Duration.between(startAt, endAt).toMinutes();
        if (minutes < 15 || minutes > 180) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Session duration must be between 15 and 180 minutes");
        }
    }

    private void scheduleRemindersForBooking(Long bookingId, Instant startAt, Instant now) {
        createReminderIfFuture(bookingId, startAt.minus(24, ChronoUnit.HOURS), ReminderType.H24, now);
        createReminderIfFuture(bookingId, startAt.minus(1, ChronoUnit.HOURS), ReminderType.H1, now);
        createReminderIfFuture(bookingId, startAt.minus(10, ChronoUnit.MINUTES), ReminderType.M10, now);
    }

    private void createReminderIfFuture(Long bookingId, Instant remindAt, ReminderType type, Instant now) {
        if (remindAt.isAfter(now)) {
            ReminderJob job = new ReminderJob();
            job.setBookingId(bookingId);
            job.setRemindAt(remindAt);
            job.setType(type);
            reminderJobRepository.save(job);
        }
    }

    private Booking loadBooking(Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> BusinessException.notFound("Booking not found"));
    }

    private void requireParticipant(ExchangeRequest req, Long actorId) {
        if (!Objects.equals(req.getRequesterId(), actorId) && !Objects.equals(req.getProviderId(), actorId)) {
            throw BusinessException.forbidden("You do not have access to this exchange request");
        }
    }

    private void requireBookingParticipant(Booking booking, Long actorId) {
        if (!Objects.equals(booking.getTeacherId(), actorId) && !Objects.equals(booking.getLearnerId(), actorId)) {
            throw BusinessException.forbidden("You do not have access to this booking");
        }
    }

    private void recordHistory(
            Long requestId,
            ExchangeStatus from,
            ExchangeStatus to,
            Long actorId,
            String reason,
            Instant at
    ) {
        ExchangeStatusHistory entry = new ExchangeStatusHistory();
        entry.setRequestId(requestId);
        entry.setFromStatus(from);
        entry.setToStatus(to);
        entry.setActorId(actorId);
        entry.setReason(reason);
        entry.setCreatedAt(at);
        historyRepository.save(entry);
    }

    private void saveOutbox(String aggregateType, Long aggregateId, String eventType, Object payload) {
        outboxEventRepository.save(
                outboxEventFactory.create(aggregateType, String.valueOf(aggregateId),
                        eventType, "exchange-service", payload)
        );
    }

    private BookingDto toBookingDto(Booking booking, ExchangeRequest req) {
        String offerTitle = resolveOfferTitle(req);
        String skillName = resolveSkillName(req);
        return new BookingDto(
                booking.getId(),
                booking.getRequestId(),
                booking.getTeacherId(),
                resolveUserName(booking.getTeacherId()),
                booking.getLearnerId(),
                resolveUserName(booking.getLearnerId()),
                offerTitle,
                skillName,
                booking.getStartAt(),
                booking.getEndAt(),
                booking.getMode(),
                booking.getMeetingType(),
                booking.getStatus(),
                booking.getRescheduleCount(),
                req != null ? req.getAgenda() : null,
                booking.getCreatedAt(),
                booking.getUpdatedAt()
        );
    }

    private String resolveOfferTitle(ExchangeRequest req) {
        if (req == null) {
            return "Skill Session";
        }
        try {
            return skillCatalogPort.getOfferSnapshot(req.getOfferId()).title();
        } catch (Exception ignored) {
            return "Skill Offer #" + req.getOfferId();
        }
    }

    private String resolveSkillName(ExchangeRequest req) {
        if (req == null) {
            return null;
        }
        try {
            return skillCatalogPort.getOfferSnapshot(req.getOfferId()).skillName();
        } catch (Exception ignored) {
            return null;
        }
    }

    private String resolveUserName(Long userId) {
        try {
            return userGatewayPort.getUserSummary(userId).fullName();
        } catch (Exception ignored) {
            return "Peer #" + userId;
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
