package com.educhain.exchange.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.exchange.client.InternalAvailabilityDto;
import com.educhain.exchange.client.UserGatewayPort;
import com.educhain.exchange.dto.FreeSlotDto;
import com.educhain.exchange.entity.Booking;
import com.educhain.exchange.entity.DeliveryMode;
import com.educhain.exchange.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Computes conflict-free IST booking windows from user availability minus confirmed bookings and buffers.
 */
@Service
@RequiredArgsConstructor
public class FreeSlotService {

    public static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");
    public static final int BUFFER_MINUTES = 10;
    private static final int STEP_MINUTES = 30;
    private static final int MAX_RANGE_DAYS = 31;
    private static final int MAX_SLOTS_RETURNED = 200;
    private static final Set<Integer> ALLOWED_DURATIONS = Set.of(30, 45, 60, 90);
    private static final DateTimeFormatter TIME_OUT_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final UserGatewayPort userGatewayPort;
    private final BookingRepository bookingRepository;

    private record Window(Instant start, Instant end, DeliveryMode mode) {
    }

    /**
     * Computes open IST candidate slots for {@code userId} across {@code [from, to]} respecting buffers and lead time.
     */
    @Transactional(readOnly = true)
    public List<FreeSlotDto> computeFreeSlots(Long userId, Instant from, Instant to, int durationMinutes) {
        if (!ALLOWED_DURATIONS.contains(durationMinutes)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "durationMin must be 30, 45, 60, or 90");
        }
        if (from == null || to == null || !to.isAfter(from)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "to timestamp must be after from timestamp");
        }
        if (Duration.between(from, to).toDays() > MAX_RANGE_DAYS) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Free-slot lookup window cannot exceed 31 days");
        }

        Instant now = Instant.now();
        Instant minAllowedStart = maxInstant(from, now.plus(1, ChronoUnit.HOURS));
        if (!to.isAfter(minAllowedStart)) {
            return List.of();
        }

        InternalAvailabilityDto availability = userGatewayPort.getAvailability(userId);
        List<Booking> bookings = bookingRepository.findConfirmedForUserInRange(
                userId,
                from.minus(BUFFER_MINUTES, ChronoUnit.MINUTES),
                to.plus(BUFFER_MINUTES, ChronoUnit.MINUTES)
        );

        List<Window> blockedIntervals = buildBlockedIntervals(availability, bookings, minAllowedStart, to);
        List<Window> openWindows = buildCandidateDayWindows(availability, minAllowedStart, to);
        List<Window> available = subtractAll(openWindows, blockedIntervals);

        available.sort(Comparator.comparing(Window::start));

        List<FreeSlotDto> result = new ArrayList<>();
        Duration slotDuration = Duration.ofMinutes(durationMinutes);
        Duration step = Duration.ofMinutes(STEP_MINUTES);

        for (Window w : available) {
            Instant cursor = alignUpToQuarterHour(maxInstant(w.start(), minAllowedStart));
            Instant limit = minInstant(w.end(), to);
            while (!cursor.plus(slotDuration).isAfter(limit)) {
                Instant slotEnd = cursor.plus(slotDuration);
                ZonedDateTime startIst = cursor.atZone(IST_ZONE);
                ZonedDateTime endIst = slotEnd.atZone(IST_ZONE);
                result.add(new FreeSlotDto(
                        cursor,
                        slotEnd,
                        w.mode(),
                        startIst.toLocalDate().toString(),
                        startIst.toLocalTime().format(TIME_OUT_FORMATTER),
                        endIst.toLocalTime().format(TIME_OUT_FORMATTER)
                ));
                if (result.size() >= MAX_SLOTS_RETURNED) {
                    return result;
                }
                cursor = cursor.plus(step);
            }
        }
        return result;
    }

    private List<Window> buildCandidateDayWindows(
            InternalAvailabilityDto availability,
            Instant from,
            Instant to
    ) {
        LocalDate startDate = from.atZone(IST_ZONE).toLocalDate();
        LocalDate endDate = to.atZone(IST_ZONE).toLocalDate();

        List<Window> windows = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            int dayOfWeek = date.getDayOfWeek().getValue();
            if (availability.weeklySlots() != null) {
                for (InternalAvailabilityDto.WeeklySlot slot : availability.weeklySlots()) {
                    if (slot.dayOfWeek() != null && slot.dayOfWeek() == dayOfWeek) {
                        addDateTimeWindow(windows, date, slot.startTime(), slot.endTime(), parseMode(slot.mode()));
                    }
                }
            }
            if (availability.exceptions() != null) {
                String dateStr = date.toString();
                for (InternalAvailabilityDto.AvailabilityException ex : availability.exceptions()) {
                    if ("EXTRA".equalsIgnoreCase(ex.type()) && dateStr.equals(ex.exceptionDate())) {
                        addDateTimeWindow(windows, date, ex.startTime(), ex.endTime(), DeliveryMode.BOTH);
                    }
                }
            }
        }
        return windows;
    }

    private List<Window> buildBlockedIntervals(
            InternalAvailabilityDto availability,
            List<Booking> bookings,
            Instant from,
            Instant to
    ) {
        List<Window> blocked = new ArrayList<>();
        for (Booking booking : bookings) {
            blocked.add(new Window(
                    booking.getStartAt().minus(BUFFER_MINUTES, ChronoUnit.MINUTES),
                    booking.getEndAt().plus(BUFFER_MINUTES, ChronoUnit.MINUTES),
                    DeliveryMode.BOTH
            ));
        }

        if (availability.exceptions() != null) {
            LocalDate startDate = from.atZone(IST_ZONE).toLocalDate();
            LocalDate endDate = to.atZone(IST_ZONE).toLocalDate();
            for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
                String dateStr = date.toString();
                for (InternalAvailabilityDto.AvailabilityException ex : availability.exceptions()) {
                    if ("BLOCKED".equalsIgnoreCase(ex.type()) && dateStr.equals(ex.exceptionDate())) {
                        addDateTimeWindow(blocked, date, ex.startTime(), ex.endTime(), DeliveryMode.BOTH);
                    }
                }
            }
        }
        return blocked;
    }

    private void addDateTimeWindow(
            List<Window> target,
            LocalDate date,
            String startStr,
            String endStr,
            DeliveryMode mode
    ) {
        if (startStr == null || endStr == null) {
            return;
        }
        LocalTime startTime = LocalTime.parse(startStr);
        LocalTime endTime = LocalTime.parse(endStr);
        if (!endTime.isAfter(startTime)) {
            return;
        }
        Instant start = date.atTime(startTime).atZone(IST_ZONE).toInstant();
        Instant end = date.atTime(endTime).atZone(IST_ZONE).toInstant();
        target.add(new Window(start, end, mode));
    }

    private List<Window> subtractAll(List<Window> open, List<Window> blocked) {
        List<Window> current = new ArrayList<>(open);
        for (Window block : blocked) {
            List<Window> next = new ArrayList<>();
            for (Window win : current) {
                if (!block.end().isAfter(win.start()) || !block.start().isBefore(win.end())) {
                    next.add(win);
                    continue;
                }
                if (block.start().isAfter(win.start())) {
                    next.add(new Window(win.start(), block.start(), win.mode()));
                }
                if (block.end().isBefore(win.end())) {
                    next.add(new Window(block.end(), win.end(), win.mode()));
                }
            }
            current = next;
        }
        return current;
    }

    private DeliveryMode parseMode(String mode) {
        if (mode == null) {
            return DeliveryMode.BOTH;
        }
        try {
            return DeliveryMode.valueOf(mode.toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return DeliveryMode.BOTH;
        }
    }

    private Instant alignUpToQuarterHour(Instant instant) {
        long seconds = instant.getEpochSecond();
        long mod = seconds % 900;
        if (mod == 0 && instant.getNano() == 0) {
            return instant;
        }
        long aligned = seconds - mod + 900;
        return Instant.ofEpochSecond(aligned);
    }

    private Instant maxInstant(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private Instant minInstant(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
