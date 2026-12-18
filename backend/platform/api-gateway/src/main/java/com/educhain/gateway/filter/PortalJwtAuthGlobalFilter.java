package com.educhain.gateway.filter;

import com.educhain.common.core.context.CorrelationIdHolder;
import com.educhain.common.core.dto.ApiResponse;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.gateway.config.GatewaySecurityProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.JWSKeySelector;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;

/**
 * Reactive JWT validation and portal-audience enforcement filter at the API Gateway.
 */
@Slf4j
@Component
public class PortalJwtAuthGlobalFilter implements GlobalFilter, Ordered {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final List<String> PUBLIC_PREFIXES = List.of(
            "/api/auth/",
            "/api/departments",
            "/api/users/public/",
            "/api/skills/categories",
            "/actuator/health",
            "/actuator/info",
            "/fallback/"
    );

    private final GatewaySecurityProperties properties;
    private final ObjectMapper objectMapper;
    private volatile ConfigurableJWTProcessor<SecurityContext> jwtProcessor;

    public PortalJwtAuthGlobalFilter(GatewaySecurityProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /**
     * Test hook for injecting an in-memory RSA public key processor without calling a remote JWKS endpoint.
     */
    public void setPublicKeyForTesting(RSAPublicKey publicKey) {
        ConfigurableJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector((header, context) -> List.of(publicKey));
        this.jwtProcessor = processor;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest sanitizedRequest = exchange.getRequest().mutate()
                .headers(h -> {
                    h.remove("X-User-Id");
                    h.remove("X-User-Portal");
                    h.remove("X-Tenant-Id");
                })
                .build();

        if (!properties.isJwtEnabled() || HttpMethod.OPTIONS.equals(sanitizedRequest.getMethod())) {
            return chain.filter(exchange.mutate().request(sanitizedRequest).build());
        }

        String path = sanitizedRequest.getURI().getPath();
        if (isPublic(path)) {
            return chain.filter(exchange.mutate().request(sanitizedRequest).build());
        }

        String token = extractToken(sanitizedRequest, path);
        if (token == null) {
            return writeError(exchange, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Missing Bearer access token");
        }

        try {
            JWTClaimsSet claims = getOrBuildProcessor().process(token, null);
            Date exp = claims.getExpirationTime();
            if (exp == null || exp.toInstant().isBefore(Instant.now())) {
                return writeError(exchange, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Access token expired");
            }
            String portal = (claims.getAudience() != null && !claims.getAudience().isEmpty())
                    ? claims.getAudience().get(0)
                    : "";
            if (!isPortalAllowed(path, sanitizedRequest.getMethod(), portal)) {
                return writeError(exchange, HttpStatus.FORBIDDEN, ErrorCode.WRONG_PORTAL,
                        "Token portal '" + portal + "' is not authorized for " + path);
            }

            Object tenantObj = claims.getClaim("tenantId");
            String tenantId = tenantObj != null ? String.valueOf(tenantObj) : "1";

            ServerHttpRequest forwarded = sanitizedRequest.mutate()
                    .header("X-User-Id", claims.getSubject())
                    .header("X-User-Portal", portal)
                    .header("X-Tenant-Id", tenantId)
                    .build();
            return chain.filter(exchange.mutate().request(forwarded).build());
        } catch (Exception ex) {
            log.debug("Gateway JWT validation failed for {}: {}", path, ex.getMessage());
            return writeError(exchange, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Invalid access token");
        }
    }

    private boolean isPublic(String path) {
        return PUBLIC_PREFIXES.stream().anyMatch(path::startsWith);
    }

    private String extractToken(ServerHttpRequest request, String path) {
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            return authHeader.substring(BEARER_PREFIX.length()).trim();
        }
        if (path.startsWith("/ws")) {
            return request.getQueryParams().getFirst("access_token");
        }
        return null;
    }

    private boolean isPortalAllowed(String path, HttpMethod method, String portal) {
        if (path.startsWith("/api/admin/")) {
            return "admin".equalsIgnoreCase(portal);
        }
        if (path.startsWith("/api/skills/verification-requests")) {
            return "mentor".equalsIgnoreCase(portal) && isMentorVerificationRoute(path, method)
                    || "student".equalsIgnoreCase(portal) && HttpMethod.POST.equals(method) && path.equals("/api/skills/verification-requests");
        }
        if (path.startsWith("/api/mentorship/office-hours")
                && !HttpMethod.GET.equals(method)
                && !path.endsWith("/book")) {
            return "mentor".equalsIgnoreCase(portal);
        }
        if (path.startsWith("/api/mentorship/applications")
                || path.startsWith("/api/mentorship/mentors/me")
                || path.startsWith("/api/mentorship/requests/incoming")
                || (path.startsWith("/api/mentorship/broadcasts")
                && HttpMethod.POST.equals(method)
                && !path.endsWith("/register"))) {
            return "mentor".equalsIgnoreCase(portal);
        }
        return "student".equalsIgnoreCase(portal)
                || "mentor".equalsIgnoreCase(portal)
                || "admin".equalsIgnoreCase(portal);
    }

    private boolean isMentorVerificationRoute(String path, HttpMethod method) {
        return HttpMethod.GET.equals(method) || path.endsWith("/decision");
    }

    private ConfigurableJWTProcessor<SecurityContext> getOrBuildProcessor() {
        if (jwtProcessor == null) {
            synchronized (this) {
                if (jwtProcessor == null) {
                    try {
                        long ttlMs = properties.getJwksCacheMinutes() * 60_000L;
                        JWKSource<SecurityContext> jwkSource = JWKSourceBuilder
                                .create(URI.create(properties.getJwksUri()).toURL())
                                .cache(ttlMs, Math.max(30_000L, ttlMs / 2))
                                .build();
                        ConfigurableJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
                        JWSKeySelector<SecurityContext> selector =
                                new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource);
                        processor.setJWSKeySelector(selector);
                        this.jwtProcessor = processor;
                    } catch (Exception ex) {
                        throw new IllegalStateException("Failed to initialize gateway JWKS processor", ex);
                    }
                }
            }
        }
        return jwtProcessor;
    }

    private Mono<Void> writeError(ServerWebExchange exchange, HttpStatus status, ErrorCode code, String message) {
        String corrId = exchange.getResponse().getHeaders().getFirst(CorrelationIdHolder.HEADER_NAME);
        ApiResponse<Void> body = new ApiResponse<>(
                false,
                null,
                null,
                com.educhain.common.core.dto.ApiError.of(code, message),
                Instant.now(),
                corrId
        );
        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException ex) {
            bytes = ("{\"success\":false,\"error\":{\"code\":\"" + code.name() + "\"}}")
                    .getBytes(StandardCharsets.UTF_8);
        }
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 2;
    }
}
