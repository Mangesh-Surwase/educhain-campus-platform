package com.educhain.exchange.repository;

import com.educhain.exchange.entity.BookingLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface BookingLockRepository extends JpaRepository<BookingLock, Long> {

    @Modifying
    @Query(value = "INSERT IGNORE INTO booking_locks (user_id, updated_at) VALUES (:userId, :now)", nativeQuery = true)
    void insertIgnore(@Param("userId") Long userId, @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from BookingLock b where b.userId = :userId")
    Optional<BookingLock> findByUserIdForUpdate(@Param("userId") Long userId);
}
