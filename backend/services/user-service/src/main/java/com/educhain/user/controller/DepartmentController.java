package com.educhain.user.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.user.dto.DepartmentDto;
import com.educhain.user.service.DepartmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public campus departments lookup endpoint.
 */
@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
@Tag(name = "Departments", description = "Academic departments lookup")
public class DepartmentController {

    private final DepartmentService departmentService;

    @Operation(summary = "List active college departments")
    @GetMapping
    public ResponseEntity<ApiResponse<List<DepartmentDto>>> listDepartments() {
        return ResponseEntity.ok(ApiResponse.ok(departmentService.listDepartments()));
    }
}
