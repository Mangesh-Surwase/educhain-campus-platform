package com.educhain.admin.repository;

import com.educhain.admin.domain.AnalyticsDaily;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface AnalyticsDailyRepository extends JpaRepository<AnalyticsDaily, LocalDate> {
    List<AnalyticsDaily> findTop30ByOrderByMetricDateDesc();
}
