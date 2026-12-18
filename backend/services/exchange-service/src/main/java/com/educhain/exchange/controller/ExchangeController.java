package com.educhain.exchange.controller;

import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.dto.PageMeta;
import com.educhain.common.security.annotation.RequirePortal;
import com.educhain.common.security.model.CurrentUser;
import com.educhain.common.security.model.PortalType;
import com.educhain.exchange.dto.AcceptExchangeRequest;
import com.educhain.exchange.dto.CounterProposeRequest;
import com.educhain.exchange.dto.CreateExchangeRequest;
import com.educhain.exchange.dto.ExchangeRequestDetailDto;
import com.educhain.exchange.dto.ExchangeRequestDto;
import com.educhain.exchange.dto.ReasonRequest;
import com.educhain.exchange.entity.ExchangeStatus;
import com.educhain.exchange.service.ExchangeRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for creating and transitioning skill exchange requests (Master Spec Section 12.7).
 */
@RestController
@RequestMapping("/api/exchanges")
@RequiredArgsConstructor
@RequirePortal({PortalType.STUDENT, PortalType.MENTOR})
@Tag(name = "Exchange Requests", description = "Create, view, accept, decline, counter-propose, and cancel requests")
public class ExchangeController {

    private final ExchangeRequestService requestService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new skill exchange request")
    public ApiResponse<ExchangeRequestDto> create(
            CurrentUser user,
            @Valid @RequestBody CreateExchangeRequest request
    ) {
        return ApiResponse.ok(requestService.createRequest(user.userId(), request));
    }

    @GetMapping
    @Operation(summary = "List sent or received exchange requests")
    public ApiResponse<List<ExchangeRequestDto>> list(
            CurrentUser user,
            @RequestParam(defaultValue = "sent") String role,
            @RequestParam(required = false) ExchangeStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int clampedSize = Math.min(Math.max(size, 1), 50);
        Page<ExchangeRequestDto> result = requestService.listRequests(
                user.userId(), role, status, PageRequest.of(Math.max(page, 0), clampedSize));
        return ApiResponse.paged(result.getContent(),
                new PageMeta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get exchange request details, history, counter-proposals, and slot proposals")
    public ApiResponse<ExchangeRequestDetailDto> detail(CurrentUser user, @PathVariable Long id) {
        return ApiResponse.ok(requestService.getDetail(user.userId(), id));
    }

    @PostMapping("/{id}/accept")
    @Operation(summary = "Accept a pending exchange request as provider")
    public ApiResponse<ExchangeRequestDetailDto> accept(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) AcceptExchangeRequest body
    ) {
        return ApiResponse.ok(requestService.accept(user.userId(), id, body));
    }

    @PostMapping("/{id}/decline")
    @Operation(summary = "Decline a pending exchange request as provider")
    public ApiResponse<ExchangeRequestDto> decline(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ReasonRequest body
    ) {
        return ApiResponse.ok(requestService.decline(user.userId(), id, body));
    }

    @PostMapping("/{id}/counter")
    @Operation(summary = "Counter-propose session duration or credits before acceptance")
    public ApiResponse<ExchangeRequestDetailDto> counter(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody CounterProposeRequest body
    ) {
        return ApiResponse.ok(requestService.counterPropose(user.userId(), id, body));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an exchange request")
    public ApiResponse<ExchangeRequestDto> cancel(
            CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ReasonRequest body
    ) {
        return ApiResponse.ok(requestService.cancel(user.userId(), id, body));
    }
}
