package com.educhain.gateway.controller;

import com.educhain.common.core.context.CorrelationIdHolder;
import com.educhain.common.core.dto.ApiError;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.exception.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Ensures gateway-level errors (404 No Route, 503 Discovery Unavailable, etc.) return standard {@link ApiResponse}.
 */
@Slf4j
@Order(-2)
@Component
@RequiredArgsConstructor
public class GatewayErrorWebExceptionHandler implements ErrorWebExceptionHandler {

    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        HttpStatusCode status = HttpStatus.INTERNAL_SERVER_ERROR;
        ErrorCode errorCode = ErrorCode.INTERNAL_ERROR;
        String message = "Gateway encountered an unexpected error";

        if (ex instanceof ResponseStatusException rse) {
            status = rse.getStatusCode();
            if (status.value() == 404) {
                errorCode = ErrorCode.NOT_FOUND;
                message = "Requested route or resource was not found";
            } else if (status.value() == 429) {
                errorCode = ErrorCode.RATE_LIMITED;
                message = "Too many requests";
            } else {
                message = rse.getReason() != null ? rse.getReason() : status.toString();
            }
        } else {
            log.error("Unhandled gateway exception on {}", exchange.getRequest().getURI().getPath(), ex);
        }

        String corrId = exchange.getResponse().getHeaders().getFirst(CorrelationIdHolder.HEADER_NAME);
        ApiResponse<Void> body = new ApiResponse<>(
                false,
                null,
                null,
                ApiError.of(errorCode, message),
                Instant.now(),
                corrId
        );

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException jsonEx) {
            bytes = ("{\"success\":false,\"error\":{\"code\":\"" + errorCode.name() + "\"}}")
                    .getBytes(StandardCharsets.UTF_8);
        }

        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
