package com.educhain.admin.repository;

import com.educhain.admin.domain.Report;
import com.educhain.admin.domain.ReportPriority;
import com.educhain.admin.domain.ReportStatus;
import com.educhain.admin.domain.ReportTargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long> {

    @Query("""
            SELECT r FROM Report r
            WHERE (:priority IS NULL OR r.priority = :priority)
              AND (:status IS NULL OR r.status = :status)
              AND (:targetType IS NULL OR r.targetType = :targetType)
            ORDER BY CASE WHEN r.priority = 'URGENT' THEN 0 ELSE 1 END ASC, r.createdAt DESC
            """)
    List<Report> searchReports(
            @Param("priority") ReportPriority priority,
            @Param("status") ReportStatus status,
            @Param("targetType") ReportTargetType targetType
    );

    List<Report> findByReportedUserIdOrderByCreatedAtDesc(Long reportedUserId);

    boolean existsByIncidentId(Long incidentId);
}
