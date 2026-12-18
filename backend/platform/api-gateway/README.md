# api-gateway

Spring Cloud Gateway (reactive) entry point for EduChain (port `8080`).

## Responsibilities
- Routes `/api/**` and `/ws/**` to all 9 business services via Eureka (`lb://`).
- Generates/propagates `X-Correlation-Id` and OWASP security headers.
- Enforces CORS for the 3 frontend portals (`5173`, `5174`, `5175`).
- Applies Redis token-bucket rate limiting (`20 req/min` IP on `/api/auth/**`, `100 req/min` on APIs).
- Validates RS256 JWTs and enforces portal `aud` claims (`student` | `mentor` | `admin`) when `GATEWAY_JWT_ENABLED=true` (enabled in Phase 1).
- Provides Resilience4j circuit-breaker fallbacks in standard `ApiResponse` JSON format.

## Environment Variables
- `SERVER_PORT` (default `8080`)
- `EUREKA_HOST` (default `localhost`)
- `REDIS_HOST`, `REDIS_PORT`
- `GATEWAY_JWT_ENABLED` (`false` in Phase 0, `true` from Phase 1)
- `JWKS_URI`
- `STUDENT_ORIGIN`, `MENTOR_ORIGIN`, `ADMIN_ORIGIN`
