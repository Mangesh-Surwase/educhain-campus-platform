package com.educhain.mentorship.repository;

import com.educhain.mentorship.entity.VerificationTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VerificationTaskRepository extends JpaRepository<VerificationTask, Long> {

    List<VerificationTask> findByVerificationIdOrderByCreatedAtDesc(Long verificationId);
}
