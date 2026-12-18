package com.educhain.user.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.common.events.model.EventTopics;
import com.educhain.common.events.outbox.OutboxEventFactory;
import com.educhain.user.dto.AvailabilityExceptionDto;
import com.educhain.user.dto.AvailabilityResponse;
import com.educhain.user.dto.AvailabilitySlotDto;
import com.educhain.user.entity.Availability;
import com.educhain.user.entity.AvailabilityException;
import com.educhain.user.repository.AvailabilityExceptionRepository;
import com.educhain.user.repository.AvailabilityRepository;
import com.educhain.user.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Manages weekly availability slots and date exceptions with 15-minute granularity and overlap rejection.
 */
@Service
@RequiredArgsConstructor
public class AvailabilityService {

    private final AvailabilityRepository availabilityRepository;
    private final AvailabilityExceptionRepository exceptionRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventFactory outboxEventFactory;

    @Transactional(readOnly = true)
    public AvailabilityResponse getAvailability(Long userId) {
        List<AvailabilitySlotDto> slots = availabilityRepository
                .findByUserIdOrderByDayOfWeekAscStartTimeAsc(userId).stream()
                .map(s -> new AvailabilitySlotDto(s.getId(), s.getDayOfWeek(), s.getStartTime(), s.getEndTime(), s.getMode()))
                .toList();

        List<AvailabilityExceptionDto> exceptions = exceptionRepository
                .findByUserIdOrderByExceptionDateAscStartTimeAsc(userId).stream()
                .map(e -> new AvailabilityExceptionDto(
                        e.getId(), e.getExceptionDate(), e.getStartTime(), e.getEndTime(), e.getType()))
                .toList();

        return new AvailabilityResponse(slots, exceptions);
    }

    /**
     * Replaces a user's weekly availability slots after validating 15-minute steps and zero overlaps.
     */
    @Transactional
    public AvailabilityResponse replaceWeeklySlots(Long userId, List<AvailabilitySlotDto> slots) {
        for (AvailabilitySlotDto slot : slots) {
            validateTimeWindow(slot.startTime(), slot.endTime());
        }

        Map<Integer, List<AvailabilitySlotDto>> byDay = slots.stream()
                .collect(Collectors.groupingBy(AvailabilitySlotDto::dayOfWeek));
        for (List<AvailabilitySlotDto> daySlots : byDay.values()) {
            List<AvailabilitySlotDto> sorted = daySlots.stream()
                    .sorted(Comparator.comparing(AvailabilitySlotDto::startTime))
                    .toList();
            for (int i = 1; i < sorted.size(); i++) {
                if (sorted.get(i).startTime().isBefore(sorted.get(i - 1).endTime())) {
                    throw new BusinessException(
                            ErrorCode.CONFLICT,
                            "Weekly availability slots on day " + sorted.get(i).dayOfWeek() + " must not overlap");
                }
            }
        }

        availabilityRepository.deleteByUserId(userId);
        List<Availability> entities = slots.stream().map(dto -> {
            Availability a = new Availability();
            a.setUserId(userId);
            a.setDayOfWeek(dto.dayOfWeek());
            a.setStartTime(dto.startTime());
            a.setEndTime(dto.endTime());
            a.setMode(dto.mode());
            return a;
        }).toList();
        availabilityRepository.saveAll(entities);

        outboxEventRepository.save(outboxEventFactory.create(
                "Availability",
                String.valueOf(userId),
                EventTopics.AVAILABILITY_UPDATED,
                "user-service",
                Map.of("userId", userId, "slotCount", entities.size())
        ));

        return getAvailability(userId);
    }

    @Transactional
    public AvailabilityExceptionDto addException(Long userId, AvailabilityExceptionDto dto) {
        validateTimeWindow(dto.startTime(), dto.endTime());

        AvailabilityException entity = new AvailabilityException();
        entity.setUserId(userId);
        entity.setExceptionDate(dto.exceptionDate());
        entity.setStartTime(dto.startTime());
        entity.setEndTime(dto.endTime());
        entity.setType(dto.type());
        AvailabilityException saved = exceptionRepository.save(entity);

        outboxEventRepository.save(outboxEventFactory.create(
                "Availability",
                String.valueOf(userId),
                EventTopics.AVAILABILITY_UPDATED,
                "user-service",
                Map.of("userId", userId, "exceptionDate", saved.getExceptionDate().toString())
        ));

        return new AvailabilityExceptionDto(
                saved.getId(), saved.getExceptionDate(), saved.getStartTime(), saved.getEndTime(), saved.getType());
    }

    @Transactional
    public void deleteException(Long userId, Long exceptionId) {
        AvailabilityException existing = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> BusinessException.notFound("Availability exception not found"));
        if (!existing.getUserId().equals(userId)) {
            throw BusinessException.forbidden("You do not own this availability exception");
        }
        exceptionRepository.delete(existing);
    }

    private void validateTimeWindow(LocalTime start, LocalTime end) {
        if (!start.isBefore(end)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Start time must be before end time");
        }
        if (!isQuarterHour(start) || !isQuarterHour(end)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "Availability times must align to 15-minute intervals");
        }
    }

    private boolean isQuarterHour(LocalTime time) {
        return time.getSecond() == 0 && time.getNano() == 0 && (time.getMinute() % 15 == 0);
    }
}
