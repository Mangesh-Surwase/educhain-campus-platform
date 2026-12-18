package com.educhain.gateway.controller;

import com.educhain.common.core.context.CorrelationIdHolder;
import com.educhain.common.core.dto.ApiError;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.exception.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;

import java.time.Instant;

/**
 * Circuit-breaker fallback endpoints returning the standard EduChain error envelope.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @RequestMapping("/{service}")
    public ResponseEntity<ApiResponse<Void>> serviceUnavailable(
            @PathVariable String service,
            ServerWebExchange exchange
    ) {
        String corrId = exchange.getResponse().getHeaders().getFirst(CorrelationIdHolder.HEADER_NAME);
        ApiResponse<Void> body = new ApiResponse<>(
                false,
                null,
                null,
                ApiError.of(ErrorCode.INTERNAL_ERROR,
                        "Service '" + service + "' is temporarily unavailable. Please retry shortly."),
                Instant.now(),
                corrId
        );
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
