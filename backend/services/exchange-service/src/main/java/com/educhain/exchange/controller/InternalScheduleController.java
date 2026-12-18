package com.educhain.exchange.controller;

import com.educhain.exchange.dto.BookingInternalDto;
import com.educhain.exchange.service.SchedulingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal booking snapshot endpoint protected by {@code InternalAuthFilter} for {@code session-service}.
 */
@RestController
@RequestMapping("/internal/schedule")
@RequiredArgsConstructor
public class InternalScheduleController {

    private final SchedulingService schedulingService;

    @GetMapping("/bookings/{id}")
    public BookingInternalDto getBooking(@PathVariable Long id) {
        return schedulingService.getInternalBooking(id);
    }
}
