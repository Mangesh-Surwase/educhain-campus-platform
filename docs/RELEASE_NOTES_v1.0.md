# EduChain v1.0 – Release Notes

**Release Date:** 2026-12-18  
**Status:** Production-Ready Local Release (Phases 0–10 Complete; Local-Only per `AGENTS.md` Rule #11)

---

## 1. Platform Overview

EduChain is a campus-verified peer skill-exchange, senior mentorship, and credit-economy platform built with **Java 21 + Spring Boot 3.4.5** microservices and **React 18 + TypeScript + Vite** portals.

### Backend Components (11 Deployable Services)
| Service | Port | Key Capabilities |
|---|---|---|
| `discovery-server` | `8761` | Netflix Eureka service registry |
| `api-gateway` | `8080` | Spring Cloud Gateway, Redis rate limiting, circuit breakers, RS256 JWT & portal `aud` enforcement |
| `auth-service` | `8081` | Domain/PRN registration, MailHog OTP, RS256 JWKS, rotating HttpOnly refresh tokens, Faculty Admin TOTP 2FA |
| `user-service` | `8082` | Onboarding gate, weekly availability, privacy/blocks, MinIO S3 storage, achievements, Showcase Profile & Public Transcript |
| `skill-service` | `8083` | Skill taxonomy, rich skill offers + MinIO media, Likes & Comments, FULLTEXT search, Urgent Bounty Board, verification queue |
| `exchange-service` | `8084` | Exchange request state machine, pre-session prep brief, counter/slot proposals, conflict-locked booking, `.ics` export |
| `session-service` | `8085` | Jitsi `VideoProvider` (1:1 & `BROADCAST_WEBINAR`), join tokens, heartbeats, no-show/auto-complete jobs, in-meeting safety reporting, reviews & Bayesian reputation |
| `credit-service` | `8086` | Double-entry ledger, escrow, rating-weighted settlement, Faculty credit grants, reward catalog & redemptions, Redis leaderboard |
| `mentorship-service` | `8087` | Mentor applications & directory, 1:1 mentorship workspaces (goals, milestones, check-ins, action items, mock interview rubrics), office hours, 1-to-many broadcast webinars |
| `communication-service` | `8088` | MongoDB chat & notifications, STOMP `/ws` real-time messaging/typing/read receipts, Thymeleaf/MailHog email alerts |
| `admin-service` | `8089` | Urgent safety & harassment escalation queue, user suspension/reinstatement, mentor approval bridge, campus announcements, immutable audit logs, daily analytics rollups |

### Frontend Portals (3 Apps + 6 Shared Workspace Packages)
- **`student-portal` (`5173`)**: Public landing, onboarding, Skill Explorer, Bounties, Requests, Schedule, Live Jitsi Classrooms, Wallet & Rewards, Leaderboard, Real-Time Chat, Notifications, Broadcast Webinars, Office Hours, Mentor Directory, 1:1 Mentorships.
- **`mentor-portal` (`5174`)**: All student learning flows (including Peer Learn tab) + Mentor Application (`/apply`, `/status`), My Skills Studio, Verification Queue, Broadcast Webinar hosting, Office Hours management, Mentor Impact & Capacity (`/impact`).
- **`admin-portal` (`5175`)**: Mandatory 2FA login, Security Overview, Urgent Safety & Moderation Queue (`/safety`), Mentor Approvals (`/mentor-approvals`), Credit Governance (`/credits`), Campus Announcements (`/announcements`), Audit Logs (`/audit-logs`), Recharts Analytics (`/analytics`), Safety & Alerts (`/notifications`).

---

## 2. Verification Summary

- **Backend Maven Reactor (`mvn -B -f backend/pom.xml verify`):** `BUILD SUCCESS` across all 16 reactor entries (`educhain-backend`, 4 `common-*` modules, 2 platform services, and all 9 domain services); all 36 `ddl-auto` entries verified as `validate` with Flyway migrations.
- **Frontend Workspace (`pnpm -r typecheck`, `pnpm --workspace-concurrency=1 -r test`, `pnpm --workspace-concurrency=1 -r build`):** All 9 workspace projects passed TypeScript checks, Vitest/RTL test suites (`@educhain/portal-ui` 31/31 across 12 files; `@educhain/admin-portal` 4 test files; plus all shared packages and portal apps), and Vite production builds with `manualChunks` code-splitting (all chunks under 500 kB, zero warnings).
- **Live Docker E2E Verification (`T1`–`T10`):** Verified end-to-end flows against live Docker Compose containers including `T9` (mentorship, office hours, broadcast webinar Jitsi tokens) and `T10` (Admin 2FA, mentor approval, urgent safety escalation → `SUSPEND_7D` → `auth-service` login lock, announcements, audit logs, analytics).
- **8 GB RAM / Core i3 Footprint:** `docker stats --no-stream` confirmed 12 active containers at **~2.73 GiB** within the `3.678 GiB` Docker WSL2 limit (with `-Xms128m -Xmx256m` per JVM).

---

## 3. Operational References

- Setup & Staged Startup Guide: [docs/RUNBOOK.md](RUNBOOK.md)
- Quick Start: [README.md](../README.md)
- Architecture & Phase Plans: [docs/plans/](plans/)
