package com.educhain.admin.repository;

import com.educhain.admin.domain.ModerationAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {
    List<ModerationAction> findByReportIdOrderByCreatedAtDesc(Long reportId);

    List<ModerationAction> findByTargetUserIdOrderByCreatedAtDesc(Long targetUserId);
}
