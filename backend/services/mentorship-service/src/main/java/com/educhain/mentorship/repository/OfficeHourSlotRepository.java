package com.educhain.mentorship.repository;

import com.educhain.mentorship.entity.OfficeHourSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OfficeHourSlotRepository extends JpaRepository<OfficeHourSlot, Long> {

    List<OfficeHourSlot> findByActiveTrueOrderByCreatedAtDesc();

    List<OfficeHourSlot> findByMentorIdAndActiveTrueOrderByCreatedAtDesc(Long mentorId);
}
