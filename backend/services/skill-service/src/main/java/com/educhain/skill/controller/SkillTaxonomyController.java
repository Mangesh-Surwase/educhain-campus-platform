package com.educhain.skill.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.skill.dto.SkillCategoryTreeDto;
import com.educhain.skill.service.TaxonomyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public/authenticated skill taxonomy endpoints.
 */
@RestController
@RequestMapping("/api/skills")
@RequiredArgsConstructor
@Tag(name = "Skill Taxonomy", description = "Categories and canonical campus skills")
public class SkillTaxonomyController {

    private final TaxonomyService taxonomyService;

    @Operation(summary = "List all skill categories and active skills")
    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<SkillCategoryTreeDto>>> getCategories() {
        return ResponseEntity.ok(ApiResponse.ok(taxonomyService.getCategoryTree()));
    }
}
