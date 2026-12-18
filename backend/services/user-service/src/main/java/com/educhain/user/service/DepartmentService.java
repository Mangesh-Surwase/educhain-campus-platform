package com.educhain.user.service;

import com.educhain.common.core.context.TenantContext;
import com.educhain.user.dto.DepartmentDto;
import com.educhain.user.repository.DepartmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Provides seeded campus departments for registration and onboarding forms.
 */
@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    @Transactional(readOnly = true)
    public List<DepartmentDto> listDepartments() {
        return departmentRepository.findByTenantIdOrderByIdAsc(TenantContext.getTenantId()).stream()
                .map(d -> new DepartmentDto(d.getId(), d.getName(), d.getCode()))
                .toList();
    }
}
