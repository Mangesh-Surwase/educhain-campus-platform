# EduChain – Updated Architecture & Feature Plan

> **Status:** Planning & Alignment Document (Pre-Phase 0)  
> **Inputs Analyzed:**
> - Master Blueprint: `reference/EduChain_Master_Spec (1).md`
> - Presentation: `reference/Educhain PPT (1).pptx`
> - Legacy Prototype: `reference/educhain-backend-main.zip` (`com.uniskills.main`)

---

## 1. Legacy Monolith Analysis (`educhain-backend-main`)

Inspecting the prototype in `com.uniskills.main` clarified what worked conceptually and what **must be replaced** in the production microservices rebuild:

### 1.1 Domain Flows Preserved (Conceptually)
- Core learning loop: Register/OTP → Post Skill (`TEACH` / `LEARN`) → Explore & Match → `SkillExchangeRequest` (`PENDING` / `ACCEPTED` / `REJECTED`) → `Meeting` scheduling & completion → `Feedback` & average rating calculation → `Notification` & `Dashboard` stats.

### 1.2 Architectural, Security & Functional Gaps in the Legacy Monolith
| Area | What Legacy Prototype Did | Production Requirement in New 11-Service Platform |
|---|---|---|
| **Architecture & DB** | Single Spring Boot 3.5.6 monolith, shared MySQL DB, `spring.jpa.hibernate.ddl-auto=update`, zero migrations | 11 deployable components (2 platform + 9 business services), strict **database-per-service** (`V{n}__*.sql` via Flyway, `ddl-auto: validate`) |
| **Authentication & Security** | Hardcoded HS256 JWT secret in `JwtUtils`, 24h access tokens, no refresh tokens, no portal separation, plain-text OTP via `Math.random()` on `users`, raw `new Thread()` for Brevo email | `auth-service` with **RS256 JWKS**, 15-min access + rotating HttpOnly refresh tokens, strict `aud` (`student` \| `mentor` \| `admin`), hashed OTPs in Redis/DB, Mailhog/SMTP via RabbitMQ events, TOTP 2FA for Admin |
| **Authorization (IDOR)** | `UserController.updateProfile`, `SkillController.update/delete`, and `SkillExchangeRequestController.updateStatus` lack ownership checks; `register` accepts raw `User` entity | `@RequirePortal`, role guards, and strict service-layer ownership checks on every mutation |
| **Onboarding & College Scope** | Minimal `User` (`firstName`, `lastName`, `email`, `password`, `role`, `bio`); no college domain enforcement, no PRN/Enrollment ID, no department/year/division | Single-college enforcement (domain whitelist + unique PRN/Roll No) and **complete onboarding gate** before teaching/learning |
| **Media & File Storage** | `WebConfig` serves local `file:uploads/` and `User.profileImage` stores raw Base64 (`length = 100000`) in MySQL | **MinIO S3 object storage** via `user-service` (`avatars`, `skill-media`, `attachments`, `mentor-docs`) with MIME/size validation and pre-signed URLs |
| **Skill Discovery & Social** | Free-text `category`/`proficiency`, no media, no likes/comments, N+1 rating query in `SkillService.exploreSkills`, exact-title-only `MatchingService` | Controlled taxonomy, FULLTEXT search, media attachments, **Likes & Comments**, mentor skill verification, Bayesian reputation score |
| **Scheduling & Video** | Manual pasted `meetingLink`, no slot availability, no conflict lock, no 1:N broadcast webinars, no safety controls | Availability + conflict-locked scheduling, ICS export, **Jitsi JWT rooms**, presence heartbeats, **1-to-Many Broadcast Sessions**, and **In-Meeting Harassment Reporting** |
| **Credits, Mentorship & Admin** | Zero credit wallet/ledger, zero mentorship portal, zero real-time chat (unused `websocket` dependency), zero admin moderation or analytics | `credit-service` (double-entry ledger, escrow, Faculty Admin college credit grants & perks), `mentorship-service`, `communication-service` (MongoDB + STOMP), `admin-service` |

---

## 2. Mandatory Feature Mapping Across the 11 Microservices

All new and upgraded requirements integrate cleanly into the **11-service + 3-portal** architecture without breaking service boundaries or adding Chapter 23 (Future Scope) infrastructure.

### 2.1 Strict Single-College Scope & Complete Student Onboarding
- **Services:** `auth-service` (`8081`), `user-service` (`8082`)
- **Rules & Scope:**
  - Platform operates strictly for **one configured college/university** (`tenant_id = 1`, `allowed_domains` whitelist).
  - Registration requires official university email + unique **PRN / Enrollment Number**.
  - A student cannot create skill offers or send exchange requests until `onboarding_completed = true`.
- **Schema Updates:**
  - `auth-service` (`educhain_auth`): `users` adds `prn_number VARCHAR(40)` (`UNIQUE(tenant_id, prn_number)`).
  - `user-service` (`educhain_user`): `profiles` expands with `prn_number`, `department_id`, `year_of_study` (1–4/5), `division VARCHAR(10)`, `skills_known_summary (JSON)`, `skills_wanted_summary (JSON)`, `bio`, `github_url`, `linkedin_url`, `portfolio_url`, `avatar_file_id`, `onboarding_completed BOOLEAN`, `profile_completeness INT`.
- **API & Event Updates:**
  - `POST /api/auth/student/register` & `POST /api/auth/mentor/register` accept `{fullName, email, password, prnNumber, departmentId, yearOfStudy, division}`.
  - `user.verified` event carries `{userId, email, fullName, prnNumber, departmentId, yearOfStudy, division}` so `user-service` pre-populates the profile; `PUT /api/users/me/onboarding` completes onboarding and sets `onboarding_completed = true`.

### 2.2 Rich Skill Posts with Media, Likes & Comments
- **Services:** `skill-service` (`8083`), `user-service` (`8082` MinIO), `communication-service` (`8088`)
- **Rules & Scope:**
  - Skill offerings support uploading project screenshots, architecture diagrams, or certificates to MinIO (`skill-media` bucket, max 5 MB per image/PDF).
  - Campus peers can **Like** (toggle) and **Comment** (public doubts, questions, replies) on skill posts.
- **Schema Updates (`educhain_skill`):**
  - `skill_offers` adds `likes_count INT DEFAULT 0`, `comments_count INT DEFAULT 0`.
  - New `skill_offer_media` (`id`, `offer_id`, `file_id`, `media_type` [`IMAGE`, `CERTIFICATE`, `SCREENSHOT`], `caption`, `sort_order`, `created_at`).
  - New `skill_offer_likes` (`id`, `offer_id`, `user_id`, `created_at`, `UNIQUE(offer_id, user_id)`).
  - New `skill_offer_comments` (`id`, `offer_id`, `author_id`, `parent_comment_id`, `content VARCHAR(1000)`, `status` [`VISIBLE`, `HIDDEN`], `created_at`, `updated_at`).
- **API & Event Updates:**
  - `POST /api/skills/offers/{id}/media`, `DELETE /api/skills/offers/{id}/media/{mediaId}` (Owner).
  - `POST /api/skills/offers/{id}/like` & `DELETE /api/skills/offers/{id}/like` (Auth).
  - `GET /api/skills/offers/{id}/comments`, `POST /api/skills/offers/{id}/comments`, `DELETE /api/skills/offers/{id}/comments/{commentId}` (Auth/Owner/Admin).
  - RabbitMQ events: `skill.offer_liked`, `skill.offer_commented` → consumed by `communication-service` to notify the post author.

### 2.3 Three Dedicated Portals & Senior-as-Mentor Model
- **Services:** `auth-service` (`8081`), `mentorship-service` (`8087`), `api-gateway` (`8080`)
- **Rules & Scope:**
  - **Student Portal** (`aud=student`, port `5173`), **Mentor/Senior Portal** (`aud=mentor`, port `5174`), **Admin Portal** (`aud=admin`, port `5175`).
  - Capable 3rd/4th-year seniors (and faculty/club leads) register/apply on the Mentor Portal, submit achievements/placement proofs, and get approved by the Faculty Admin.
  - Approved mentors mentor juniors **and** retain a **"Learn" tab** in `mentor-portal` to request peer skills as learners.
- **API & Event Updates:**
  - Gateway & service endpoints supporting peer learning (`GET/POST /api/skills/**`, `/api/exchanges/**`, `/api/sessions/**`) permit both `aud=student` and `aud=mentor`, while mentor-only routes (`/api/mentorship/office-hours`, `/api/mentorship/broadcasts`, `/api/skills/verification-requests`) strictly require `aud=mentor` + `APPROVED` status.
  - `mentor.application_approved` → `auth-service` grants `MENTOR` role and activates mentor portal capabilities.

### 2.4 Rich Public Senior / Mentor Showcase Profile
- **Services:** `user-service` (`8082`), `mentorship-service` (`8087`), `skill-service` (`8083`), `session-service` (`8085`)
- **Rules & Scope:**
  - Clicking any senior/teacher opens a comprehensive **Showcase Profile** containing bio, department/year/division, verified skills, posted skill cards with media, cumulative Bayesian rating & student reviews, teaching/mentoring stats, and uploaded **Achievements / Hackathon Wins / Certificates**.
- **Schema Updates (`educhain_user`):**
  - New `user_achievements` (`id`, `user_id`, `title`, `category` [`HACKATHON`, `PLACEMENT`, `CERTIFICATION`, `COMPETITION`, `OTHER`], `issuer`, `achieved_date`, `description`, `proof_file_id`, `created_at`).
- **API Updates:**
  - `GET/POST/DELETE /api/users/me/achievements` and `GET /api/users/{id}/achievements`.
  - `GET /api/users/{id}/showcase` (returns profile, achievements, privacy-filtered contact links) paired with frontend queries to `skill-service`, `session-service`, and `mentorship-service` (or `mentorship-service` `GET /api/mentorship/mentors/{id}`).

### 2.5 Broadcast Live Sessions / Placement Experience Webinars (1-to-Many)
- **Services:** `mentorship-service` (`8087`), `exchange-service` (`8084`), `session-service` (`8085`), `communication-service` (`8088`)
- **Rules & Scope:**
  - Approved Seniors/Mentors can publish **1-to-Many Broadcast Sessions** (e.g., *"How I Cracked TCS Digital / Interview Experience & Live Q&A"*).
  - Any student on campus can discover and register to join the live Jitsi broadcast room; attendees receive reminders and can submit post-session ratings.
- **Schema Updates:**
  - `mentorship-service` (`educhain_mentorship`):
    - New `broadcast_sessions` (`id`, `tenant_id`, `host_id`, `title`, `topic_category` [`PLACEMENT_EXPERIENCE`, `TECH_TALK`, `RESUME_CLINIC`, `WORKSHOP_QNA`], `company_or_tag`, `description`, `scheduled_start`, `duration_minutes`, `max_capacity`, `registered_count`, `status` [`PUBLISHED`, `LIVE`, `COMPLETED`, `CANCELLED`], `session_id`, `created_at`).
    - New `broadcast_registrations` (`id`, `broadcast_id`, `student_id`, `question_prompt VARCHAR(500)`, `status` [`REGISTERED`, `CANCELLED`, `ATTENDED`], `registered_at`, `UNIQUE(broadcast_id, student_id)`).
  - `session-service` (`educhain_session`):
    - `sessions` adds `session_mode VARCHAR(20) DEFAULT 'PEER_1ON1'` (`PEER_1ON1`, `MENTOR_1ON1`, `BROADCAST_WEBINAR`), `max_participants INT DEFAULT 2`, `safety_flagged BOOLEAN DEFAULT FALSE`.
- **API & Event Updates:**
  - `POST /api/mentorship/broadcasts` (MEN), `GET /api/mentorship/broadcasts` (Auth), `GET /api/mentorship/broadcasts/{id}` (Auth), `POST /api/mentorship/broadcasts/{id}/register` (STU/MEN), `DELETE /api/mentorship/broadcasts/{id}/register`, `POST /api/mentorship/broadcasts/{id}/cancel` (Host/Admin).
  - `session-service` `GET /api/sessions/{id}/join-token` authorizes the host (as Jitsi moderator) and all registered `session_participants` (as participants) for `BROADCAST_WEBINAR` rooms.
  - Events: `mentorship.broadcast_scheduled`, `mentorship.broadcast_registered`, `mentorship.broadcast_cancelled` → triggers calendar reminders (`exchange-service`), room creation (`session-service`), and campus announcements/notifications (`communication-service`).

### 2.6 Rating-Driven Credit Allocation & College Benefits
- **Services:** `session-service` (`8085`), `credit-service` (`8086`), `admin-service` (`8089`)
- **Rules & Scope:**
  - Students rate teachers/mentors after sessions (`1–5` stars + tags + feedback).
  - In addition to automatic session credit settlement, an assigned **Faculty Admin** reviews high-rated teachers/mentors and approves **Official College Credit Grants** and **College Reward Redemptions** (e.g., activity credits, lab/event passes, merit certificates, stipend eligibility).
- **Schema Updates (`educhain_credit`):**
  - New `college_credit_grants` (`id`, `user_id`, `source_type` [`SESSION_RATING_MILESTONE`, `BROADCAST_HOST`, `MENTOR_IMPACT`, `FACULTY_AWARD`], `suggested_credits`, `approved_credits`, `avg_rating_snapshot`, `sessions_count_snapshot`, `status` [`PENDING_APPROVAL`, `APPROVED`, `REJECTED`], `reviewed_by_admin_id`, `remarks`, `decided_at`, `created_at`).
  - New `reward_catalog` (`id`, `tenant_id`, `title`, `description`, `category` [`COLLEGE_CREDIT`, `EVENT_PASS`, `CERTIFICATE`, `PERK`], `credit_cost`, `stock_remaining`, `active`).
  - New `reward_redemptions` (`id`, `user_id`, `reward_id`, `credits_spent`, `status` [`REQUESTED`, `APPROVED`, `FULFILLED`, `REJECTED`], `reviewed_by`, `remarks`, `created_at`, `fulfilled_at`).
  - `ledger_entries.entry_type` includes `FACULTY_CREDIT_GRANT` and `REWARD_REDEEM`.
- **API & Event Updates:**
  - `GET /api/credits/rewards`, `POST /api/credits/rewards/{id}/redeem`, `GET /api/credits/rewards/me` (Auth).
  - `GET /api/admin/credits/grants`, `POST /api/admin/credits/grants` (award/approve), `POST /api/admin/credits/grants/{id}/decision` (ADM).
  - `CRUD /api/admin/credits/rewards`, `POST /api/admin/credits/redemptions/{id}/decision` (ADM).
  - Events: `credit.faculty_grant_approved`, `credit.reward_redeemed`.

### 2.7 In-Meeting Safety, Harassment Reporting & Assigned Faculty Admin
- **Services:** `session-service` (`8085`), `admin-service` (`8089`), `communication-service` (`8088`), `auth-service` (`8081`)
- **Rules & Scope:**
  - A dedicated **College Faculty Admin** oversees platform safety (`ADMIN` / `SUPER_ADMIN` with mandatory 2FA).
  - Both live video rooms (`/sessions/:id`) and session history expose a prominent **"Report Misconduct / Harassment"** action to protect female students and all participants.
  - Submitting a safety report immediately captures session metadata (participants, room name, join/leave timestamps, reporter statement), flags the session, can trigger immediate session termination/freeze if critical, and routes an **URGENT** ticket to the Faculty Admin.
- **Schema Updates:**
  - `session-service` (`educhain_session`): `sessions.safety_flagged BOOLEAN DEFAULT FALSE`; new `session_safety_incidents` (`id`, `session_id`, `reporter_id`, `reported_user_id`, `category` [`HARASSMENT`, `INAPPROPRIATE_LANGUAGE`, `UNSAFE_BEHAVIOR`, `SPAM`, `OTHER`], `severity` [`HIGH`, `CRITICAL`], `description`, `participant_log_snapshot (JSON)`, `end_session_immediately BOOLEAN`, `created_at`).
  - `admin-service` (`educhain_admin`): `reports` adds `priority VARCHAR(15) DEFAULT 'NORMAL'` (`NORMAL`, `URGENT`), `session_id BIGINT NULL`, `incident_snapshot_json JSON NULL`.
- **API & Event Updates:**
  - `POST /api/sessions/{id}/safety-report` (Participant — captures logs, flags session, publishes `session.safety_reported`).
  - `admin-service` consumes `session.safety_reported` → creates `URGENT` moderation ticket + emits `admin.urgent_safety_alert` to Faculty Admin via `communication-service`.
  - Faculty Admin actions (`WARN`, `SUSPEND_1D`, `SUSPEND_7D`, `SUSPEND_30D`, `BAN`) publish `admin.user_suspended` → `auth-service` revokes all refresh tokens & locks login immediately.

### 2.8 Complementary Production-Grade Enhancements (4 Additions)
1. **Urgent Skill Bounty Board (`skill-service` + `exchange-service` + `credit-service`):**
   - Extends `learning_needs` with `bounty_status` (`OPEN`, `CLAIMED`, `FULFILLED`, `EXPIRED`) and `expires_at` for urgent pre-exam/assignment help; claiming triggers standard `ExchangeRequest` + credit escrow.
2. **Pre-Session Prep Brief & Takeaways (`exchange-service` + `session-service`):**
   - Optional `agenda` & `prep_links` (client-rendered only) attached at request time, surfaced inside the Jitsi room sidebar alongside shared `session_notes` takeaways on completion.
3. **Automated No-Show & Late-Cancel Accountability (`session-service` + `credit-service`):**
   - `NoShowDetectionJob` checks join heartbeats 10 min after start, refunds the present learner, and records a reliability + credit penalty against the absent party.
4. **Verifiable Public Skill Transcript (`user-service` + `skill-service` + `session-service`):**
   - Privacy-controlled public resume URL (`/transcript/:slug`) displaying mentor-verified skills, broadcast talks hosted, total teaching hours, and Bayesian rating with print-to-PDF support (without blockchain infrastructure).

---

## 3. Updated Phase-by-Phase Build Order (Side-by-Side Full-Stack Micro-Phases)

**Execution Rules:**
- **Local-Only Until Production-Ready:** Keep all commits/files local; do **NOT** push to GitHub until the full platform is production-ready and explicitly approved for push.
- **Side-by-Side Backend + Functional Frontend:** Every backend service phase is paired immediately with clean, functional UI screens in `frontend/` (`student-portal:5173`, `mentor-portal:5174`, `admin-portal:5175`) so every feature can be tested end-to-end in the browser right away. Heavy visual polish comes after all core features work.
- **One Micro-Phase Per Turn:** Each phase is split into small sequential sub-phases (`A`, `B`, `C`, `D`...). Only **one sub-phase** is implemented per turn, verified with builds/tests, and paused for human review/browser testing.

| Phase | Target Component(s) | Side-by-Side Backend + Frontend Scope |
|---|---|---|
| **Phase 0** *(Done)* | **Foundation & Platform** | Repo docs, Docker Compose (MySQL 9 schemas, Redis, Mongo, RabbitMQ, MinIO, Mailhog), Parent POM, `common-*` libs, `discovery-server` (`8761`), `api-gateway` (`8080`) |
| **Phase 1** | **`auth-service` (`8081`) + `frontend/` Auth Shell** | **1A:** Flyway + domain/PRN registration + OTP/Mailhog · **1B:** Portal logins (`aud`), RS256 JWKS, refresh rotation, TOTP 2FA, Gateway JWT enforcement · **1C:** `frontend/` `pnpm` monorepo (`ui`, `api-client`, `auth-lib`, `utils`) · **1D:** Functional Register/Verify/Login/2FA screens across `student-portal`, `mentor-portal`, `admin-portal` |
| **Phase 2** | **`user-service` (`8082`) + Onboarding & Showcase UI** | Comprehensive onboarding (PRN, dept, year, division, skills summary), availability calendar, privacy/blocks, MinIO (`avatars`, `skill-media`, `attachments`, `mentor-docs`), `user_achievements`, Showcase Profile & Public Transcript UI |
| **Phase 3** | **`skill-service` (`8083`) + Explore, Posts & Bounties UI** | Taxonomy & seed data, rich skill offers + MinIO media, **Likes & Comments**, FULLTEXT search, learning needs + **Urgent Bounty Board**, swap matcher, Explore/Post/Detail/Bounty UI |
| **Phase 4** | **`exchange-service` (`8084`) + Requests & Calendar UI** | Request state machine (+ pre-session prep brief), 72h expiry job, slot proposals, conflict-locked booking, ICS export, reminders, Requests & Calendar UI |
| **Phase 5** | **`session-service` (`8085`) + Live Jitsi & Safety UI** | Jitsi `VideoProvider` (1:1 & `BROADCAST_WEBINAR`), join tokens, heartbeats, no-show/auto-complete jobs, **In-Meeting Harassment/Misconduct Report**, reviews & Bayesian reputation, Live Room & Feedback UI |
| **Phase 6** | **`credit-service` (`8086`) + Wallet, Perks & Leaderboard UI** | Double-entry ledger, escrow, rating-weighted settlement, **Faculty Credit Grants**, **Reward Catalog & Redemptions**, Redis leaderboard, Wallet/Rewards/Leaderboard UI |
| **Phase 7** | **`communication-service` (`8088`) + Chat & Notifications UI** | MongoDB chat & notification feed, STOMP `/ws`, Thymeleaf email alerts (safety, likes/comments, reminders), Real-Time Chat & Notification Bell UI |
| **Phase 8** | **`mentorship-service` (`8087`) + `mentor-portal` Features** | Mentor application/approval flow, office hours, **1-to-Many Broadcast Webinars**, 1:1 mentorship workspaces (goals, milestones, check-ins, action items, mock interview rubrics), skill verification E2E, Mentor "Learn" tab & Student Mentor Directory UI |
| **Phase 9** | **`admin-service` (`8089`) + `admin-portal` Features** | Faculty Admin portal (+2FA), **Urgent Safety & Harassment Queue**, user suspension/ban, credit grant & reward approvals, taxonomy, announcements, audit logs, Recharts analytics UI |
| **Phase 10** | **Stabilization, UI Polish & Release (`v1.0`)** | Cross-service contract tests, OWASP & performance pass, visual UI polish across all 3 portals, full Docker Compose & runbooks |

---

## 4. Detailed Phase 1 Sub-Phase Breakdown (`auth-service` + Auth UI)

1. **Phase 1A – `auth-service` Core Schema, College Domain/PRN Registration & OTP Verification**
   - Create `backend/services/auth-service` (`com.educhain.auth`, port `8081`, registered in `backend/pom.xml`).
   - Flyway `V1__create_auth_tables.sql`: Section 11.1 tables (`users` with `prn_number`, `roles`, `user_roles`, `refresh_tokens`, `otp_tokens`, `password_reset_tokens`, `totp_secrets`, `login_attempts`, `allowed_domains`, `outbox_event`, `processed_event`), seeded roles, default `college.edu.in` domain, and initial `SUPER_ADMIN` from env.
   - Implement `POST /api/auth/student/register`, `POST /api/auth/mentor/register`, `POST /api/auth/verify-otp`, `POST /api/auth/resend-otp` with domain whitelist, unique PRN check, BCrypt (cost 12), Redis OTP cooldown/attempt limits, outbox `user.registered`, and Thymeleaf email via Mailhog.
   - Verify with unit/MVC tests + `mvn -B -f backend/pom.xml verify`.

2. **Phase 1B – `auth-service` Portal Logins, RS256 JWKS, Refresh Rotation, TOTP 2FA & Gateway Enforcement**
   - RS256 key loading (plus dev keypair setup instructions/bootstrap) and `GET /api/auth/.well-known/jwks.json`.
   - Implement `POST /api/auth/student/login`, `POST /api/auth/mentor/login` (`403 WRONG_PORTAL` on mismatch, 5-failure 15-min lockout), `POST /api/auth/admin/login`, `POST /api/auth/admin/login/2fa`.
   - Implement `POST /api/auth/refresh` (rotation + family revocation on reuse), `/logout`, `/logout-all`, `/forgot-password`, `/reset-password`, `/change-password`, `/2fa/setup`, `/2fa/confirm`.
   - Publish `user.verified` (with PRN, dept, year, division) & `user.suspended` via outbox relay; turn on `GATEWAY_JWT_ENABLED=true` in `api-gateway` and verify portal enforcement.
   - Verify with unit/integration tests + `mvn -B -f backend/pom.xml verify`.

3. **Phase 1C – `frontend/` Monorepo Foundation & Shared Packages**
   - Initialize `frontend/package.json`, `pnpm-workspace.yaml`, strict TypeScript, ESLint/Prettier.
   - Build `packages/utils` (Zod schemas for college email, PRN, password ≥10 chars, OTP), `packages/ui` (clean functional Tailwind primitives: Button, Input, Select, Card, Alert, Modal, Badge), `packages/api-client` (Axios instance, `ApiResponse` unwrap, silent 401 refresh interceptor), and `packages/auth-lib` (in-memory token store, `useAuth()`, `RequireAuth(portal)` guard).
   - Verify with `pnpm` type-check, build, and Vitest unit tests.

4. **Phase 1D – Functional Auth Screens Across All 3 Portals**
   - Build clean working auth routes & authenticated placeholder dashboards in:
     - `apps/student-portal` (`5173`): `/register` (with PRN, Dept, Year, Division), `/verify`, `/login`, `/forgot`, `/reset`, `/` (signed-in status + logout).
     - `apps/mentor-portal` (`5174`): `/register`, `/verify`, `/login`, `/forgot`, `/` (enforcing `aud=mentor`).
     - `apps/admin-portal` (`5175`): `/login` (with TOTP 2FA step), `/` (Faculty Admin placeholder).
   - Verify with Vitest/RTL component tests + manual end-to-end browser test checklist (Mailhog OTP → Student login → Mentor portal `WRONG_PORTAL` check → Admin 2FA login).
