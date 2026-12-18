# EduChain – University Skill Exchange Platform

Campus-verified peer learning, senior mentorship, and credit-economy platform built with Java 21, Spring Boot 3.4.x microservices, and three dedicated React + TypeScript portals (`student-portal`, `mentor-portal`, `admin-portal`).

## Architecture (11 Deployable Backend Components + 3 Portals)

| Port | Component | Responsibility |
|---|---|---|
| `8761` | `discovery-server` | Netflix Eureka service registry |
| `8080` | `api-gateway` | Spring Cloud Gateway (routing, CORS, rate limiting, JWT/portal `aud` guard) |
| `8081` | `auth-service` | Identity, PRN/domain verification, OTP, RS256 JWKS, refresh rotation, 2FA |
| `8082` | `user-service` | Onboarding profiles, availability, privacy, blocks, achievements, MinIO file storage |
| `8083` | `skill-service` | Taxonomy, rich skill offers + media, likes/comments, search, bounties, verification |
| `8084` | `exchange-service` | Exchange request state machine & conflict-locked scheduling + reminders |
| `8085` | `session-service` | Jitsi video (1:1 & 1-to-many broadcasts), heartbeats, safety reporting, reviews |
| `8086` | `credit-service` | Double-entry ledger, escrow, Faculty credit grants, reward catalog, leaderboard |
| `8087` | `mentorship-service` | Mentor applications, office hours, 1:1 mentorships, broadcast webinars |
| `8088` | `communication-service` | MongoDB + STOMP real-time chat & in-app/email notifications |
| `8089` | `admin-service` | Moderation, urgent safety queue, mentor approvals, announcements, audit logs, analytics |
| `5173` | `student-portal` | Student React portal (`aud=student`) |
| `5174` | `mentor-portal` | Mentor / Senior React portal (`aud=mentor`, includes Peer Learn tab) |
| `5175` | `admin-portal` | Faculty Admin React portal (`aud=admin`, mandatory TOTP 2FA) |

## Quick Start

1. Copy environment variables:
   ```bash
   cp .env.example .env
   ```
2. Start infrastructure & microservices (see [docs/RUNBOOK.md](docs/RUNBOOK.md) for 8 GB RAM staged startup):
   ```powershell
   ./scripts/run-local.ps1
   ```
3. Verify backend tests:
   ```bash
   mvn -B -f backend/pom.xml verify
   ```
4. Start frontend portals:
   ```bash
   pnpm --dir frontend install
   pnpm --dir frontend --filter @educhain/student-portal dev
   pnpm --dir frontend --filter @educhain/mentor-portal dev
   pnpm --dir frontend --filter @educhain/admin-portal dev
   ```
5. Verify endpoints:
   - Student Portal: `http://localhost:5173`
   - Mentor Portal: `http://localhost:5174`
   - Admin Portal: `http://localhost:5175`
   - Eureka Dashboard: `http://localhost:8761`
   - Gateway Health: `http://localhost:8080/actuator/health`
   - MailHog Inbox (OTPs & emails): `http://localhost:8025`

## Documentation
- [Operations Runbook](docs/RUNBOOK.md)
- [Master Spec](docs/EDUCHAIN_MASTER_SPEC.md)
- [Updated Feature Plan](docs/UPDATED_FEATURE_PLAN.md)
- [Architecture Decisions](docs/DECISIONS.md)
- [Agent Operating Rules](AGENTS.md)
