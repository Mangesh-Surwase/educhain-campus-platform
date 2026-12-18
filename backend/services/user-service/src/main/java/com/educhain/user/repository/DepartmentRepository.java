package com.educhain.user.repository;

import com.educhain.user.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DepartmentRepository extends JpaRepository<Department, Long> {
    List<Department> findByTenantIdOrderByIdAsc(Long tenantId);

    boolean existsByIdAndTenantId(Long id, Long tenantId);
}
