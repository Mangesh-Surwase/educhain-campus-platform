package com.educhain.user.repository;

import com.educhain.user.entity.AvailabilityException;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AvailabilityExceptionRepository extends JpaRepository<AvailabilityException, Long> {
    List<AvailabilityException> findByUserIdOrderByExceptionDateAscStartTimeAsc(Long userId);
}
