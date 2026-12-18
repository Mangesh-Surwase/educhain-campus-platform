package com.educhain.skill.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.dto.PageMeta;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.skill.dto.SkillCardDto;
import com.educhain.skill.dto.SkillOfferDetailDto;
import com.educhain.skill.dto.SkillSearchCriteria;
import com.educhain.skill.dto.SuggestedTeacherDto;
import com.educhain.skill.entity.DeliveryMode;
import com.educhain.skill.entity.SkillLevel;
import com.educhain.skill.service.SkillDiscoveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * Marketplace search, skill detail, trending offers, and explainable teacher suggestions.
 */
@RestController
@RequestMapping("/api/skills")
@RequiredArgsConstructor
@Tag(name = "Skill Discovery", description = "Search, filter, trending offers, and teacher suggestions")
public class SkillDiscoveryController {

    private final SkillDiscoveryService discoveryService;

    @Operation(summary = "Search and filter active skill offerings")
    @GetMapping("/offers")
    public ResponseEntity<ApiResponse<List<SkillCardDto>>> searchOffers(
            CurrentUser currentUser,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long skillId,
            @RequestParam(required = false) SkillLevel level,
            @RequestParam(required = false) DeliveryMode mode,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) BigDecimal minRating,
            @RequestParam(defaultValue = "false") boolean verifiedOnly,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        SkillSearchCriteria criteria = new SkillSearchCriteria(
                q, categoryId, skillId, level, mode, department, minRating, verifiedOnly, sort, page, size
        );
        Page<SkillCardDto> result = discoveryService.searchOffers(currentUser.userId(), criteria);
        PageMeta meta = new PageMeta(
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
        return ResponseEntity.ok(ApiResponse.paged(result.getContent(), meta));
    }

    @Operation(summary = "Get full skill offer detail including media, proofs, and comments")
    @GetMapping("/offers/{id:[0-9]+}")
    public ResponseEntity<ApiResponse<SkillOfferDetailDto>> getOfferDetail(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.ok(discoveryService.getOfferDetail(currentUser.userId(), id)));
    }

    @Operation(summary = "List top trending campus skill offers")
    @GetMapping("/trending")
    public ResponseEntity<ApiResponse<List<SkillCardDto>>> getTrending(
            CurrentUser currentUser,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return ResponseEntity.ok(ApiResponse.ok(discoveryService.getTrendingOffers(currentUser.userId(), limit)));
    }

    @Operation(summary = "Get explainable suggested teachers for a learning need")
    @GetMapping("/needs/{id:[0-9]+}/suggestions")
    public ResponseEntity<ApiResponse<List<SuggestedTeacherDto>>> getSuggestedTeachers(
            CurrentUser currentUser,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                discoveryService.getSuggestedTeachers(currentUser.userId(), id)));
    }
}
