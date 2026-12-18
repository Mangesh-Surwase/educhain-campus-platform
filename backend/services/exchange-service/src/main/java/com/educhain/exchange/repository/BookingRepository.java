package com.educhain.exchange.repository;

import com.educhain.exchange.entity.Booking;
import com.educhain.exchange.entity.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
            select count(b) > 0 from Booking b
            where b.status = com.educhain.exchange.entity.BookingStatus.CONFIRMED
              and (b.teacherId = :userId or b.learnerId = :userId)
              and (:excludeBookingId is null or b.id <> :excludeBookingId)
              and b.startAt < :windowEnd
              and b.endAt > :windowStart
            """)
    boolean existsOverlappingBooking(
            @Param("userId") Long userId,
            @Param("windowStart") Instant windowStart,
            @Param("windowEnd") Instant windowEnd,
            @Param("excludeBookingId") Long excludeBookingId
    );

    @Query("""
            select b from Booking b
            where b.status = com.educhain.exchange.entity.BookingStatus.CONFIRMED
              and (b.teacherId = :userId or b.learnerId = :userId)
              and b.startAt < :to
              and b.endAt > :from
            order by b.startAt asc
            """)
    List<Booking> findConfirmedForUserInRange(
            @Param("userId") Long userId,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
            select b from Booking b
            where (b.teacherId = :userId or b.learnerId = :userId)
              and b.startAt >= :from
              and b.startAt < :to
            order by b.startAt asc
            """)
    List<Booking> findAllForUserInRange(
            @Param("userId") Long userId,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    Optional<Booking> findByRequestIdAndStatus(Long requestId, BookingStatus status);
}
