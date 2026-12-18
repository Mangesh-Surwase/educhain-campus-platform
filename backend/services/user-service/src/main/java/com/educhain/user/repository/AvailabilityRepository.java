package com.educhain.user.repository;

import com.educhain.user.entity.Availability;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AvailabilityRepository extends JpaRepository<Availability, Long> {
    List<Availability> findByUserIdOrderByDayOfWeekAscStartTimeAsc(Long userId);

    void deleteByUserId(Long userId);
}
