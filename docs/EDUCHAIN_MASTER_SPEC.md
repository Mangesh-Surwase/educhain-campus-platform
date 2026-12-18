# EduChain – University Skill Exchange Platform
## Product Requirements, Architecture & Implementation Blueprint (v1.1 – 11-Service Edition)

| | |
|---|---|
| **Project** | EduChain – University Skill Exchange Platform |
| **Document type** | Master reference for AI-assisted implementation (Google Antigravity IDE) |
| **Team** | Vaibhav Sutar (B58), Vinayak Jadhav (B16), Pranav Telvekar (B60), Mangesh Surwase (B55) |
| **Architecture style** | Microservices – Java / Spring Boot backend, React (Vite) frontends, three separate portals |
| **Status of source project** | Prototype exists (auth, skill posting, search/request, scheduler, dashboard, video). Credit system, AI recommendation, admin panel are planned |
| **Document date** | 27 November 2026 |
| **Backend size** | 11 deployable components: 2 platform services + 9 business microservices. Everything else is listed as *Future Scope* (Chapter 23) |

---

# 0. How to Use This Document with Antigravity

This document is written so that an AI coding agent can read it top to bottom and implement the system incrementally. Follow these rules when you give it to the agent.

## 0.1 Recommended workflow

1. Place this file in the repository root as `docs/EDUCHAIN_MASTER_SPEC.md`.
2. Also create `AGENTS.md` (or the rules file your IDE reads) containing the **Agent Operating Rules** from section 0.2.
3. Ask the agent to implement **one phase at a time** from Chapter 20 (Implementation Plan). Never ask for "the whole project" in one prompt.
4. After each phase, make the agent run the **Definition of Done** checklist of that phase (build passes, tests pass, Docker Compose starts, Swagger loads).
5. Commit after every phase. Tag releases (`v0.1-foundation`, `v0.2-auth`, ...).
6. If the agent needs to deviate from this spec, it must write the reason in `docs/DECISIONS.md` (Architecture Decision Record format).

## 0.2 Agent Operating Rules (copy into AGENTS.md)

- Treat this document as the single source of truth. If two sections conflict, the section with the higher chapter number for implementation details wins; ask the human when still unclear.
- Use the exact package names, service names, ports, table names and API paths defined here.
- Every microservice owns its own database schema. **No service reads another service's tables.** Cross-service data is obtained through REST (via Feign/WebClient) or events.
- Every endpoint must have: request validation, authorization rule, OpenAPI annotation, unit test, and an integration test for the happy path.
- Never hard-code secrets. Use environment variables and `.env.example`.
- All database changes go through Flyway migrations (`V{n}__{description}.sql`). Never use `ddl-auto=update` outside local experiments.
- All APIs return the standard envelope defined in section 12.1 and use the error format defined in section 12.2.
- Write code in small, reviewable commits. After each task, run build and tests.
- Do not add a new technology that is not listed in Chapter 9 without asking.
- Prefer simple, readable code over clever code. Add Javadoc to public service methods.

## 0.3 Reading order

| If you are... | Read |
|---|---|
| A human reviewer | Chapters 1–8 |
| The agent starting a new service | Chapter 10 (service catalogue) + Chapter 11 (data model) + Chapter 12 (API) |
| The agent building a UI | Chapter 6 (features), Chapter 16 (frontend), Chapter 12 (API) |
| The agent doing DevOps | Chapters 9, 17, 18 |

---

# 1. Executive Summary

EduChain is a university-based skill exchange platform. Students teach what they know and learn what they need from other students of the same campus, without paying money. A credit system rewards teaching time and quality. Verified university identities make the exchange trustworthy.

The existing prototype proves the core loop: **Register → Post skill → Search and request → Accept and schedule → Video session → Feedback**. This blueprint upgrades the prototype into a production-grade, microservice-based platform with three separate portals:

| Portal | Audience | Purpose |
|---|---|---|
| **Student Portal** | Enrolled students (all years) | Teach, learn, schedule, earn credits, join groups, build a verified skill profile |
| **Mentor / Senior Portal** | Senior students (final-year, alumni on campus), faculty mentors, teaching assistants, club leads | Verified guidance, office hours, long-term mentorship programs, skill verification, workshops |
| **Admin Portal** | University admin / platform operators | User verification, moderation, analytics, credit policy, system configuration |

The student and mentor portals have **separate login pages, separate frontends, separate branding and separate token audiences**, while sharing one identity service. The admin portal is a third, restricted portal that is required to operate the platform safely.

### 1.1 Goals

- Build a trusted, campus-only peer learning ecosystem.
- Make every session measurable: scheduled, attended, rated, credited.
- Introduce structured mentorship by seniors, which the original prototype lacks.
- Be scalable: services can be deployed and scaled independently; multi-university support is designed in from day one (tenant concept) even if launched at a single university.

### 1.2 Non-goals for version 1

- Paid payments or real-money transactions.
- Public (non-university) registrations.
- Native mobile apps and PWA (future work).
- Anything in Chapter 23 *Future Scope* (AI recommendation engine, blockchain certificates, badges/streaks, programs, workshops, study groups, Q&A forum, push notifications/PWA, i18n, SSO, multi-university, mobile app).

---

# 2. Analysis of the Existing Project (from the Presentation)

## 2.1 What the team already defined

**Vision:** A university skill exchange platform for peer learning, verified profiles and credits.

**Problems identified:** untapped student expertise; no structured, verified medium for peer exchange; existing general platforms lack campus context and verification.

**Objectives:** secure exchange, real-time collaboration, verified learning (profiles + credits), campus networking and mentorship.

**Modules in the PPT:**

1. User Authentication & Profile (university email verification)
2. Skill Exchange Hub (post skills, search, request/accept flow)
3. Communication & Scheduling (chat, meeting scheduling)
4. Rewards & Leaderboard (credits)
5. Dashboard & Admin Panel

**Stack in the PPT:** Vite + React + Tailwind; Spring Boot; JWT; MySQL; Jitsi Meet / Agora (WebRTC).

## 2.2 Implementation status table

| Feature | Status in PPT | Action in this blueprint |
|---|---|---|
| User authentication (sign-up, login) | Done | Re-implement inside `auth-service` with portal-scoped tokens, OTP email verification, refresh tokens |
| Basic skill posting and display | Done | Move into `skill-service`; add taxonomy, levels, proof/portfolio |
| Skill search & request | Done | Move into `exchange-service`; add state machine and expiry |
| Meeting scheduler | Done | `exchange-service` (scheduling module) with availability, conflicts, reminders, ICS export |
| Personalized student dashboard | Done | Rebuild in Student Portal with real data from multiple services |
| Video integration (WebRTC) | Done | `session-service` using Jitsi with signed JWT rooms |
| Credit system logic and backend | Planned | `credit-service` with immutable ledger and escrow |
| AI recommendation engine | Planned | Future scope (MVP shows trending skills from `skill-service`) |
| Admin panel & analytics | Planned | `admin-service` (includes basic analytics) + Admin Portal |
| Blockchain certificates | Future | Future scope |
| Multi-university scale | Future | Future scope (`tenant_id` column kept in tables so it is easy later) |
| Mobile app | Future | Future scope |

## 2.3 Gaps in the current design

1. **No senior/mentor role.** The prototype treats everybody as the same type of student. Mentoring requires a trust hierarchy.
2. **Trust is only "university email".** No skill-level verification, no endorsements, no reputation score.
3. **Single-session thinking.** Learning is rarely one session. Learning paths, recurring sessions and mentorship programs are missing.
4. **No moderation / safety.** Reporting, blocking, abuse handling and session audit are not defined.
5. **No notification strategy.** Reminders, no-show handling and chat alerts are not specified.
6. **Credits are an afterthought.** An economy needs rules to prevent inflation, farming and fraud.
7. **Monolith risk.** One Spring Boot application is hard to scale and hard for an AI agent to evolve safely.

---

# 3. Existing Applications Analysis (Market Research)

To avoid reinventing the wheel, the following categories of existing products were studied. Findings come from public sources (academic reports, project showcases, platform websites) reviewed in November 2026.

## 3.1 Peer skill-exchange / time-banking apps

| Product / project | What it does | Lessons for EduChain |
|---|---|---|
| **SkillSwap (Stanford CS194H project, 2017)** | Students post topics they want to learn, send swap requests, and teach one another; a bartering system where teaching earns the ability to get help, with credits based on time spent. | Time-based credits standardise value across different skills. Keep early scope to short help sessions in a few categories, then expand. |
| **TutorSwap (thesis, 2026)** | Peer-to-peer knowledge exchange using a time-banking model where users earn minute tokens by teaching and spend them to learn. Built with React Native/Expo and published to both app stores. | Minute-based tokens are simple and fair. A mobile-friendly (PWA) experience matters because students live on phones. |
| **WPI timebanking study (MQP)** | Studied timebanking on a campus. Found that motivation is learning, practising, helping and receiving help; concerns are lack of time and trust in strangers. | Solve the two blockers: **flexible/asynchronous participation** and **trust** (verification, ratings, mentor-vouched profiles). |
| **Shellp (hackathon project)** | Campus "skill bank" where providers generate a time-stamped QR proof after a task, with an atomic ledger of credits. | Proof-of-session and an atomic, auditable ledger are good patterns. EduChain uses a session-completion confirmation by both parties plus a ledger. |
| **PeerLearn-style platforms (open showcases)** | Profiles, intelligent skill matching, reviews and verification badges, and a "favor bank" with earned credits. | Matching + verification badges + gamified credits is the common feature set — EduChain must match it and exceed it with mentors. |
| **Generic SkillSwap app concepts** | Offer skills, discover skills, request a swap, track sessions; proposals plan AI matching, video sessions, peer reviews. | Validates the roadmap. The differentiator for EduChain is **campus verification + mentor tier + governance**. |

## 3.2 Mentorship platforms

| Product | Model | Lessons for EduChain |
|---|---|---|
| **ADPList** | Open marketplace for 1:1 mentoring sessions; free to start; mentees book sessions directly with the chosen mentor, recurring bookings allowed. | A discovery-and-book model works well and feels light. Mentor profiles with availability and topics are key. |
| **MentorCruise** | Paid marketplace; subscribe to one mentor monthly; weekly check-ins and goal tracking. | Long-term mentorship needs **goals, check-ins, progress tracking** — build "Mentorship Programs". |
| **Mentorloop / Chronus / PeopleGrove (mentoring software for institutions)** | Program management: matching mentors and mentees, scheduling, progress tracking, program evaluation, reporting for administrators. Reviews note weaker areas such as action-item tracking and inefficient matching. | Admin needs **program reports and evaluation**; mentors/mentees need **action items**. Improve matching using skills + availability + goals. |
| **Handshake / 12Twenty (campus career platforms)** | Career management: jobs, events, appointments, resources, analytics for campuses. | Integrate **events/workshops, career resources and campus analytics** rather than jobs. |

## 3.3 Gap analysis – where EduChain wins

| Capability | Time-bank apps | Mentor marketplaces | Institutional mentoring software | **EduChain (target)** |
|---|---|---|---|---|
| Campus-only verified identity | Rare | No | Yes (SSO) | **Yes** |
| Peer-to-peer reciprocal exchange | Yes | No | No | **Yes** |
| Senior/faculty mentor tier | No | Yes (global) | Yes | **Yes (campus seniors, separate portal)** |
| Credit economy with ledger & anti-abuse | Basic | Money-based | No | **Yes** |
| Built-in video, chat, scheduling | Partial | Partial | Partial | **Yes** |
| AI matching | Planned | Basic | Basic | **Yes (phased)** |
| Admin analytics & moderation | Rare | Internal | Yes | **Yes** |
| Free for students | Yes | Partly | Paid | **Yes** |

**Positioning statement:** *EduChain is the only campus-verified platform that combines peer-to-peer skill exchange, a senior-mentor tier and a fair credit economy in one product.*

---

# 4. Stakeholders and Personas

## 4.1 Stakeholders

| Stakeholder | Interest |
|---|---|
| Students | Learn practical skills, earn recognition, build network |
| Senior students / mentors | Give back, build leadership profile, earn mentor badges and certificates |
| Faculty / TPO / club heads | See engagement, identify talent, run workshops |
| University admin | Safe, compliant, measurable platform |
| Development team | Maintainable, scalable system |

## 4.2 Personas

**Persona 1 – Riya, SE Computer Engineering (Student).** Good at UI design in Figma; wants to learn Spring Boot. Worried about wasting time with unreliable partners. Needs: verified profiles, ratings, easy scheduling, reminders.

**Persona 2 – Aditya, TE IT (Student, teaches many).** Teaches DSA to juniors; wants recognition and a certificate for his résumé. Needs: credit earnings, leaderboard, public verified skill badges.

**Persona 3 – Sneha, BE Final-year (Senior Mentor).** Placed at a product company; wants to guide juniors for interviews. Needs: a mentor portal with office-hour slots, mentee list, goal tracking, session notes, impact report.

**Persona 4 – Prof. Kulkarni (Faculty mentor).** Wants to endorse skills and mentor students. Needs: verified badge, office hours, mentee progress view.

**Persona 5 – Admin (Campus coordinator).** Needs to verify seniors, handle reports, monitor credit abuse, view dashboards.

## 4.3 Role and portal matrix

| Role | Portal | Login URL | Can teach | Can learn | Can mentor | Can verify skills | Moderate |
|---|---|---|---|---|---|---|---|
| `STUDENT` | Student Portal | `student.educhain.local` | Yes | Yes | No | No | No |
| `MENTOR` (senior student / alumni on campus) | Mentor Portal | `mentor.educhain.local` | Yes | Optional | Yes | Yes (endorse) | No |
| `FACULTY_MENTOR` | Mentor Portal | `mentor.educhain.local` | Yes | No | Yes | Yes (official) | No |
| `ADMIN` | Admin Portal | `admin.educhain.local` | – | – | – | – | Yes |
| `SUPER_ADMIN` | Admin Portal | `admin.educhain.local` | – | – | – | – | Yes + config |

A senior student who also wants to learn uses the Mentor Portal, which includes a "Learn" tab; the Student Portal is **not** accessible with a mentor account (and vice versa) because tokens carry a portal audience claim (see Chapter 13).

---

# 5. Product Scope and Release Plan

| Release | Name | Contents |
|---|---|---|
| **R0** | Foundation | Monorepo, infrastructure, gateway, discovery, config, CI, Docker Compose |
| **R1** | MVP (rebuild of prototype) | Auth (two portals), profiles, skills, requests, scheduling, sessions (video), basic dashboard |
| **R2** | Trust & Economy | Credit ledger, reviews, notifications, chat, leaderboard, reporting, admin portal basics |
| **R3** | Mentorship | Mentor portal complete: applications, 1:1 mentorships with goals/milestones/check-ins/action items, office hours, skill verification |
| **R4** | Hardening & v1.0 | Security review, performance, documentation, deployment |
| **R5** | Future scope | See Chapter 23 |

Priority legend used in this document (MoSCoW): **M** = Must, **S** = Should, **C** = Could, **F** = Future scope (do NOT implement in v1.0; see Chapter 23).

---

# 6. Feature Catalogue

Every feature has an ID so the agent can reference it in commits (`feat(FR-SK-03): add skill levels`). Features marked **(existing)** are already in the prototype and must be rebuilt/migrated; **(new)** are additions.

## 6.1 Common / Cross-portal features

| ID | Feature | Priority | Release | Notes |
|---|---|---|---|---|
| FR-AU-01 | University email registration with OTP verification **(existing → improved)** | M | R1 | Only allowed domains (configurable per tenant) |
| FR-AU-02 | Login with email + password, JWT access token + rotating refresh token | M | R1 | Portal-specific login endpoints |
| FR-AU-03 | Forgot / reset password via signed link | M | R1 | Token expires in 15 minutes |
| FR-AU-04 | Change password, logout all devices | S | R1 | Refresh-token revocation |
| FR-AU-05 | Account lock after repeated failures, CAPTCHA hook | S | R2 | 5 failures → 15-min lock |
| FR-AU-06 | Optional TOTP 2FA (mandatory for admins) | S | R3 | |
| FR-AU-07 | Single sign-on with college Google Workspace / Microsoft | F | Future | OAuth2 / OIDC |
| FR-PR-01 | Profile: name, department, year, bio, avatar, links | M | R1 | |
| FR-PR-02 | Skills I can teach / want to learn on profile | M | R1 | |
| FR-PR-03 | Availability calendar (weekly slots + exceptions) | M | R1 | |
| FR-PR-04 | Public profile view with badges, rating, credits earned | S | R2 | Privacy toggles |
| FR-PR-05 | Privacy & notification preferences | S | R2 | |
| FR-NT-01 | In-app notifications (bell, unread count) | M | R2 | |
| FR-NT-02 | Email notifications (templated) | M | R2 | |
| FR-NT-03 | Web push notifications | F | Future | |
| FR-NT-04 | Session reminders (24 h, 1 h, 10 min) | M | R2 | |
| FR-CH-01 | Real-time 1:1 chat with request/session context | M | R2 | WebSocket (STOMP) |
| FR-CH-02 | Chat attachments (images, PDFs ≤ 5 MB) | S | R3 | |
| FR-CH-03 | Typing indicator, read receipts, online presence | F | Future | |
| FR-RP-01 | Report user / skill post / message | M | R2 | Goes to admin queue |
| FR-RP-02 | Block user | S | R2 | |
| FR-I18-01 | English UI with i18n scaffolding (Marathi/Hindi later) | F | Future | |
| FR-A11Y-01 | Accessible UI (WCAG 2.1 AA basics), keyboard navigation | S | R2 | |
| FR-PWA-01 | Installable PWA, offline shell | F | Future | |

## 6.2 Student Portal features

| ID | Feature | Priority | Release | Notes |
|---|---|---|---|---|
| FR-SK-01 | Post a skill offering (title, category, level, description, proof links, credit rate) **(existing → improved)** | M | R1 | |
| FR-SK-02 | Post a learning need ("Looking for…") | M | R1 | |
| FR-SK-03 | Skill categories & tags (controlled taxonomy + free tags) | M | R1 | |
| FR-SK-04 | Skill levels (Beginner / Intermediate / Advanced) with self-declared and verified states | S | R1 | |
| FR-SK-05 | Search and filter by category, level, department, year, rating, availability | M | R1 | Full-text search |
| FR-SK-06 | Skill detail page with teacher info, reviews, availability | M | R1 | |
| FR-SK-07 | Save / bookmark skills | C | R2 | |
| FR-EX-01 | Send exchange request (learn X from Y), optional "swap" (offer Z in return) **(existing → improved)** | M | R1 | |
| FR-EX-02 | Accept / decline / counter-propose request | M | R1 | |
| FR-EX-03 | Request auto-expiry (72 h) and cancellation | S | R1 | |
| FR-EX-04 | Request timeline with status history | S | R2 | |
| FR-SC-01 | Propose meeting time from teacher's availability **(existing → improved)** | M | R1 | |
| FR-SC-02 | Conflict detection, time-zone handling, reschedule (max 2) | M | R1 | |
| FR-SC-03 | Add to calendar (ICS) / Google Calendar link | S | R2 | |
| FR-SC-04 | Recurring sessions (weekly series) | F | Future | |
| FR-SE-01 | Join video session (Jitsi room with signed token) **(existing → improved)** | M | R1 | |
| FR-SE-02 | Session lifecycle: Scheduled → Live → Completed / No-show / Cancelled | M | R1 | |
| FR-SE-03 | Both-party completion confirmation and duration capture | M | R2 | Triggers credit transfer |
| FR-SE-04 | Shared notes / whiteboard link / resource sharing during session | F | Future | |
| FR-SE-05 | Post-session feedback and rating (1–5 + tags + comment) | M | R2 | |
| FR-CR-01 | Credit wallet, balance, history **(new)** | M | R2 | |
| FR-CR-02 | Earn credits by teaching (time × rate × quality multiplier) | M | R2 | |
| FR-CR-03 | Spend credits to learn (escrow at booking) | M | R2 | |
| FR-CR-04 | Welcome bonus & monthly caps/decay rules | S | R2 | See Chapter 14 |
| FR-CR-05 | Dispute a credit transfer | S | R3 | Admin resolves |
| FR-LB-01 | Campus leaderboard (monthly, all-time, by department, by skill) | S | R2 | |
| FR-LB-02 | Badges & streaks | F | Future | |
| FR-DB-01 | Student dashboard: upcoming sessions, requests, credits, trending skills **(existing → improved)** | M | R1 | |
| FR-GR-01 | Study groups / skill circles (join, post, group sessions) | F | Future | |
| FR-LP-01 | Learning goals and learning paths (ordered skills) | F | Future | |
| FR-AI-01 | "Recommended teachers for you" | F | Future | |
| FR-FM-01 | Q&A forum / doubt board with credit bounty | F | Future | |
| FR-MN-01 | Browse mentors, request a mentor, book office hours | M | R3 | Cross-portal |
| FR-CT-01 | Download verified certificates / skill badges | F | Future | |

## 6.3 Mentor / Senior Portal features

| ID | Feature | Priority | Release | Notes |
|---|---|---|---|---|
| FR-MP-01 | Separate mentor login and branding | M | R1 | Portal audience = `mentor` |
| FR-MP-02 | Mentor onboarding: submit credentials (year, achievements, placement/skill proofs) → admin approval | M | R3 | Status: Pending / Approved / Rejected |
| FR-MP-03 | Mentor profile: expertise areas, mentoring style, languages, max mentees | M | R3 | |
| FR-MP-04 | Office-hour slots (recurring + one-off), capacity (1:1 or group) | M | R3 | |
| FR-MP-05 | Mentor dashboard: today's schedule, pending requests, mentee progress, impact stats | M | R3 | |
| FR-MP-06 | Accept/decline mentee requests with a mentee brief | M | R3 | |
| FR-MP-07 | **Mentorship Programs** (e.g., "8-week DSA interview prep"): goals, milestones, weekly check-ins | F | Future | |
| FR-MP-08 | Action items & session notes shared with mentee | S | R3 | |
| FR-MP-09 | Skill endorsement / verification of student skills (with short assessment or review) | M | R3 | Produces verified badge |
| FR-MP-10 | Create & host **workshops / group sessions** with registration and attendance | F | Future | |
| FR-MP-11 | Resource library: upload/share notes, roadmaps, links | F | Future | |
| FR-MP-12 | Mentor impact report & downloadable mentor certificate | F | Future | |
| FR-MP-13 | Mentor leaderboard & badges (Top Mentor, Most Helpful) | F | Future | |
| FR-MP-14 | Mentor-to-mentor community / announcements channel | F | Future | |
| FR-MP-15 | Mentor can also use "Learn" tab (peer exchange as student) | S | R3 | Same credit wallet |
| FR-MP-16 | Mock interview and résumé review session types | S | R3 | |
| FR-MP-17 | Mentors earn **mentor points** (non-spendable reputation) in addition to credits | S | R3 | |

## 6.4 Admin Portal features

| ID | Feature | Priority | Release | Notes |
|---|---|---|---|---|
| FR-AD-01 | Admin login with mandatory 2FA | M | R2 | |
| FR-AD-02 | User management: list, search, suspend, reactivate, change role | M | R2 | |
| FR-AD-03 | Mentor application review queue | M | R3 | |
| FR-AD-04 | Moderation queue for reports; actions: warn, hide content, suspend | M | R2 | |
| FR-AD-05 | Skill taxonomy management (categories, tags, merges) | S | R2 | |
| FR-AD-06 | Credit policy configuration (rates, caps, bonuses) | S | R2 | Versioned |
| FR-AD-07 | Credit adjustment & dispute resolution | S | R3 | Every adjustment audited |
| FR-AD-08 | Analytics dashboards: DAU/MAU, sessions, top skills, completion rate, no-show rate, credit flow | M | R2 | |
| FR-AD-09 | Export reports (CSV/PDF) | F | Future | |
| FR-AD-10 | Announcements / broadcast notifications | S | R2 | |
| FR-AD-11 | Audit log viewer | M | R2 | |
| FR-AD-12 | System health page (service status, queue depth) | F | Future | |
| FR-AD-13 | Tenant (university) management and domain whitelist | F | Future | |

## 6.5 Feature acceptance-criteria style

Every feature must be implemented with Given/When/Then acceptance criteria. Example for FR-EX-02:

- **Given** a request in `PENDING` state addressed to me, **when** I click Accept and select a slot, **then** the request becomes `ACCEPTED`, a session in `SCHEDULED` state is created, both users get a notification, and credits are placed in escrow.
- **Given** a request older than 72 hours, **when** I try to accept it, **then** the API returns `409 REQUEST_EXPIRED`.
- **Given** a request addressed to another user, **when** I try to accept it, **then** the API returns `403 FORBIDDEN`.

The agent must create acceptance tests following this pattern for every **M** feature.

---

# 7. Core Workflows and State Machines

## 7.1 Registration and login (two portals)

```mermaid
sequenceDiagram
  participant U as User
  participant FE as Portal Frontend
  participant GW as API Gateway
  participant AU as auth-service
  participant NT as communication-service
  U->>FE: Fill registration form (university email)
  FE->>GW: POST /api/auth/student/register
  GW->>AU: forward
  AU->>AU: validate domain, create user (PENDING_VERIFICATION)
  AU-->>NT: event user.registered (OTP)
  NT-->>U: Email with 6-digit OTP
  U->>FE: Enter OTP
  FE->>GW: POST /api/auth/verify-otp
  AU->>AU: user -> ACTIVE
  U->>FE: Login
  FE->>GW: POST /api/auth/student/login
  AU-->>FE: access JWT (aud=student) + refresh token (httpOnly cookie)
```

Rules:
- OTP: 6 digits, valid 10 minutes, max 5 attempts, resend after 60 seconds.
- The student login endpoint **rejects** mentor/admin accounts with `403 WRONG_PORTAL`. The mentor login endpoint rejects students. Admin login is on a separate path and needs 2FA.
- Mentor registration is **invite- or application-based**: a mentor registers with a university email, then submits the mentor application; until approved, the account can only access the "Application status" page.

## 7.2 Skill exchange request lifecycle

States of `ExchangeRequest`:

```
DRAFT → PENDING → ACCEPTED → SCHEDULED → COMPLETED
                ↘ DECLINED
                ↘ EXPIRED (72h no response)
                ↘ CANCELLED (by requester)
ACCEPTED/SCHEDULED → CANCELLED (by either party, with policy)
```

| Transition | Who | Guard | Side effects |
|---|---|---|---|
| DRAFT→PENDING | Learner | learner has enough credits for the estimated duration (or swap offered) | Notify teacher; event `exchange.requested` |
| PENDING→ACCEPTED | Teacher | request not expired; slot free | Event `exchange.accepted`; exchange-service creates a session proposal |
| PENDING→DECLINED | Teacher | – | Optional reason; notify learner |
| PENDING→EXPIRED | System job | 72 h elapsed | Notify learner |
| ACCEPTED→SCHEDULED | Both | slot confirmed by both | Session created; credits escrowed |
| SCHEDULED→CANCELLED | Either | > 2 h before start = free; < 2 h = penalty policy | Escrow released/forfeited |
| SCHEDULED→COMPLETED | System | session completed & confirmed | Credit transfer; review prompt |

## 7.3 Session lifecycle

```
SCHEDULED → LIVE → AWAITING_CONFIRMATION → COMPLETED
         ↘ CANCELLED
         ↘ NO_SHOW_TEACHER / NO_SHOW_LEARNER (system, 10 min after start with no join)
AWAITING_CONFIRMATION → DISPUTED → RESOLVED_BY_ADMIN
```

- `LIVE` starts when the first participant joins the Jitsi room (webhook or client event).
- Duration is computed from the overlap time of both participants (heartbeat events every 30 s).
- If both confirm "completed" or 24 h pass without a dispute, the session auto-completes and the credit transfer is executed.
- No-show: the absent party loses a reliability point; escrow is returned to the learner if the teacher no-shows.

## 7.4 Mentorship lifecycle (Mentor Portal)

```
Mentor APPLIED → UNDER_REVIEW → APPROVED | REJECTED
Mentorship Request (mentee → mentor): REQUESTED → ACCEPTED → ACTIVE → COMPLETED | TERMINATED
```

A mentorship has **goals** (S.M.A.R.T. text), **milestones** (dated), **check-ins** (weekly form), **action items** (checklist), **notes** (visible to both or private to mentor) and a closing **outcome report**.

## 7.5 Skill verification workflow

1. Student requests verification for a posted skill (attaches proof: GitHub, portfolio, certificate, project).
2. Request goes to the mentor verification queue filtered by category.
3. A mentor reviews, optionally conducts a 15-minute verification call or sends a short task.
4. Mentor submits outcome: `VERIFIED` (level assigned), `NEEDS_MORE_EVIDENCE`, or `REJECTED` with remarks.
5. `skill-service` stamps the skill with a **verified badge**, stores the verifier ID. (Verifiable certificates are Future scope.)
6. Verification expires after 12 months (re-verification prompt).

## 7.6 Reporting and moderation workflow

`REPORTED → TRIAGED → ACTION_TAKEN | DISMISSED`. Actions: warn user, remove content, temporary suspension (1/7/30 days), permanent ban. Every action creates an `audit_log` entry and notifies the reporter and the offender (with reason).

---

# 8. Non-Functional Requirements

| Category | Requirement | Target |
|---|---|---|
| Performance | API p95 latency (reads) | ≤ 300 ms; writes ≤ 500 ms (excluding video) |
| Performance | Concurrent users supported in MVP deployment | 2,000 active, 300 concurrent sessions |
| Scalability | Each service horizontally scalable, stateless | Yes (state in DB/Redis only) |
| Availability | MVP target | 99.5 % |
| Reliability | At-least-once event delivery with idempotent consumers | Required |
| Security | OWASP ASVS Level 1 baseline; OWASP Top 10 mitigations | Required |
| Privacy | Compliance with India's Digital Personal Data Protection Act, 2023 principles: consent, purpose limitation, data deletion on request | Required |
| Data retention | Chat: 12 months; session metadata: 36 months; audit logs: 24 months | Configurable |
| Accessibility | WCAG 2.1 AA for core flows | Should |
| Browser support | Last 2 versions of Chrome, Edge, Firefox, Safari; mobile Chrome/Safari | Required |
| Observability | Central logs, metrics, traces with correlation ID | Required |
| Maintainability | ≥ 70 % unit-test coverage on service layer; static analysis clean | Required |
| Portability | Run on a laptop with Docker Compose; deployable to Kubernetes | Required |
| Localization | UTC in storage; display in `Asia/Kolkata` by default | Required |
| Backup | Daily DB backup with 7-day retention | Should |

---

# 9. System Architecture and Technology Stack

## 9.1 Architecture overview

```mermaid
flowchart TB
  subgraph Clients
    SP[Student Portal<br/>React + Vite]
    MP[Mentor Portal<br/>React + Vite]
    AP[Admin Portal<br/>React + Vite]
  end
  SP --> GW
  MP --> GW
  AP --> GW
  GW[api-gateway<br/>Spring Cloud Gateway] --> AUTH[auth-service]
  GW --> USER[user-service<br/>profiles + files]
  GW --> SKILL[skill-service]
  GW --> EXCH[exchange-service<br/>requests + scheduling]
  GW --> SESS[session-service<br/>video + reviews]
  GW --> CRED[credit-service<br/>wallet + leaderboard]
  GW --> MENT[mentorship-service]
  GW --> COMM[communication-service<br/>chat + notifications]
  GW --> ADM[admin-service<br/>moderation + analytics]
  subgraph Platform
    EUR[discovery-server Eureka]
  end
  subgraph Data
    MYSQL[(MySQL - one schema per service)]
    REDIS[(Redis)]
    MONGO[(MongoDB - chat, notifications)]
    MINIO[(MinIO / S3)]
    MQ[[RabbitMQ]]
  end
  AUTH --- MYSQL
  COMM --- MONGO
  USER --- MINIO
  EXCH -. events .-> MQ
  SESS -. events .-> MQ
  CRED -. events .-> MQ
  MQ -. events .-> COMM
```

The system has **11 deployable components**:

| # | Component | Type |
|---|---|---|
| 1 | api-gateway | Platform |
| 2 | discovery-server | Platform |
| 3 | auth-service | Business |
| 4 | user-service | Business |
| 5 | skill-service | Business |
| 6 | exchange-service | Business |
| 7 | session-service | Business |
| 8 | credit-service | Business |
| 9 | mentorship-service | Business |
| 10 | communication-service | Business |
| 11 | admin-service | Business |

## 9.2 Architectural principles

1. **Database per service**; no shared tables.
2. **Synchronous REST** for queries and commands that need an immediate answer; **asynchronous events (RabbitMQ)** for side effects (notifications, analytics, leaderboard, credit settlement).
3. **Saga (choreography)** for the "session completed → credit transfer → review prompt → leaderboard update" flow, with compensating actions.
4. **API Gateway** is the only public entry point; it validates JWTs, applies rate limits, CORS, and routes by path.
5. **Idempotency**: all event consumers and all credit operations accept an `idempotencyKey`.
6. **Tenant-aware**: every business table has `tenant_id` (default `1` = the first university).
7. **Stateless services**, configuration in each service's `application.yml` with environment-variable overrides (a config server is Future scope), secrets from environment variables.

## 9.3 Technology stack (final)

| Layer | Technology | Version guidance | Reason |
|---|---|---|---|
| Language (backend) | Java | 21 LTS | Virtual threads, long support |
| Framework | Spring Boot | 3.x latest stable | Required by team |
| Cloud toolkit | Spring Cloud (Gateway, OpenFeign, Netflix Eureka, LoadBalancer) | release train compatible with the chosen Boot version – verify on start.spring.io | Microservices plumbing |
| Security | Spring Security 6, JJWT or Nimbus JOSE | – | JWT RS256 |
| Persistence | Spring Data JPA (Hibernate), Flyway | – | Migrations |
| Primary DB | MySQL | 8.x | Matches prototype |
| Document DB | MongoDB | 7.x | Chat messages, notification feed |
| Cache / rate-limit / presence | Redis | 7.x | Sessions, OTP, counters, leaderboards (sorted sets) |
| Messaging | RabbitMQ | 3.13+ | Simple, reliable, good fit for events |
| Real-time | Spring WebSocket + STOMP (SockJS fallback) | – | Chat, presence, live notifications |
| Video | Jitsi Meet (self-hosted or `meet.jit.si` for dev) with JWT-signed rooms; Agora as alternative adapter | – | Matches PPT |
| File storage | MinIO (S3 compatible) | – | Local + cloud parity |
| API docs | springdoc-openapi | 2.x | Swagger UI |
| Mapping / boilerplate | MapStruct, Lombok | – | Less code |
| Resilience | Resilience4j | – | Circuit breaker, retry, bulkhead |
| Email | Spring Mail + Mailhog (dev) / SMTP provider (prod) | – | |
| Scheduling | Spring `@Scheduled` + ShedLock | – | Single-run jobs across instances |
| Frontend | React 18+, Vite, TypeScript | – | Required by team |
| Styling | Tailwind CSS + shadcn/ui or Headless UI | – | Rapid UI |
| State / data | TanStack Query, Zustand, React Router, React Hook Form + Zod | – | |
| Charts | Recharts | – | Admin analytics |
| Realtime client | `@stomp/stompjs`, Jitsi IFrame API | – | |
| Testing (BE) | JUnit 5, Mockito, Testcontainers, REST Assured | – | |
| Testing (FE) | Vitest, React Testing Library, Playwright (E2E) | – | |
| Build | Maven multi-module (backend), pnpm workspaces (frontend) | – | |
| Containers | Docker, Docker Compose; Kubernetes manifests/Helm later | – | |
| CI/CD | GitHub Actions | – | |
| Observability | Micrometer + Prometheus + Grafana, Loki or ELK, Zipkin / OpenTelemetry | – | |

> **Note for the agent:** use the latest stable versions at the time of implementation. If a version conflict appears between Spring Boot and Spring Cloud, resolve it using the official compatibility matrix and record the decision in `docs/DECISIONS.md`.

## 9.4 Port allocation

| Component | Port |
|---|---|
| discovery-server | 8761 |
| api-gateway | 8080 |
| auth-service | 8081 |
| user-service | 8082 |
| skill-service | 8083 |
| exchange-service | 8084 |
| session-service | 8085 |
| credit-service | 8086 |
| mentorship-service | 8087 |
| communication-service | 8088 |
| admin-service | 8089 |
| student-portal (dev) | 5173 |
| mentor-portal (dev) | 5174 |
| admin-portal (dev) | 5175 |
| MySQL / Redis / MongoDB / RabbitMQ / MinIO | 3306 / 6379 / 27017 / 5672 (UI 15672) / 9000 (UI 9001) |
| Mailhog | 1025 (SMTP) / 8025 (UI) |

---

# 10. Microservice Catalogue (11 Components)

Common conventions for **every** service:

- Package root: `com.educhain.<service>` (e.g., `com.educhain.skill`).
- Layers: `controller` → `service` → `repository`, plus `dto`, `entity`, `mapper`, `config`, `exception`, `event`, `client`. Merged services keep **one sub-package per module** (for example `com.educhain.exchange.scheduling`, `com.educhain.session.review`) so they can be split later.
- Artifact: `<service>` Maven module, Docker image `educhain/<service>`.
- Actuator endpoints `/actuator/health`, `/actuator/prometheus` enabled.
- Registers with Eureka; configuration comes from `application.yml` plus environment variables (no config server in v1.0).
- Validates the JWT itself (defence in depth) using the shared module `common-security` (`JwtAuthFilter`, `CurrentUser`, `@RequirePortal`).
- Shared libraries (Maven modules, not deployable): `common-core` (envelope, errors, utils), `common-security`, `common-events` (event DTOs, outbox helper), `common-test` (Testcontainers base classes).

## 10.0 Overview

| # | Component | Absorbs (internal modules) | Database |
|---|---|---|---|
| 1 | **api-gateway** | – | Redis (rate limit) |
| 2 | **discovery-server** | – | – |
| 3 | **auth-service** | identity, OTP, tokens, 2FA | MySQL `educhain_auth` |
| 4 | **user-service** | profile, availability, privacy, blocks, **file storage** | MySQL `educhain_user`, MinIO |
| 5 | **skill-service** | offers, needs, taxonomy, search, verification status, trending | MySQL `educhain_skill` |
| 6 | **exchange-service** | exchange requests + **scheduling** (slots, bookings, reminders, ICS) | MySQL `educhain_exchange` |
| 7 | **session-service** | sessions + video + **reviews & reputation** | MySQL `educhain_session` |
| 8 | **credit-service** | wallet, ledger, escrow, policy + **leaderboard** | MySQL `educhain_credit`, Redis |
| 9 | **mentorship-service** | mentor applications, profiles, office hours, mentorships, verification tasks | MySQL `educhain_mentorship` |
| 10 | **communication-service** | **chat + notifications** | MongoDB `educhain_comm`, Redis, MySQL `educhain_comm_cfg` |
| 11 | **admin-service** | moderation, user actions, taxonomy admin, announcements, audit log, **basic analytics** | MySQL `educhain_admin` |

## 10.1 discovery-server (Eureka)
Service registry. Standalone for dev. No business logic.

## 10.2 api-gateway
- Spring Cloud Gateway (reactive).
- Routes: `/api/auth/**`→auth-service; `/api/users/**`, `/api/files/**`, `/api/departments`→user-service; `/api/skills/**`→skill-service; `/api/exchanges/**`, `/api/schedule/**`→exchange-service; `/api/sessions/**`, `/api/reviews/**`→session-service; `/api/credits/**`→credit-service; `/api/mentorship/**`→mentorship-service; `/api/chat/**`, `/api/notifications/**`, `/ws/**`→communication-service; `/api/admin/**`→admin-service.
- Global filters: correlation ID, JWT validation (public key from auth-service JWKS), portal-audience check per route group (e.g., `/api/admin/**` requires `aud=admin`), rate limiting (Redis token bucket: 100 req/min per user, 20 req/min per IP on auth endpoints), CORS for the three portal origins, secure headers.
- Circuit-breaker fallbacks that return the standard error envelope.

## 10.3 auth-service
**Responsibility:** identity, credentials, tokens, OTP, password reset, 2FA, portal-scoped login.

| Item | Detail |
|---|---|
| Entities | `User`, `Role`, `RefreshToken`, `OtpToken`, `PasswordResetToken`, `LoginAttempt`, `TotpSecret`, `AllowedDomain` |
| Tokens | Access JWT (RS256, 15 min; claims `sub`, `tenantId`, `roles`, `aud` = `student`\|`mentor`\|`admin`, `email`, `jti`). Refresh token: opaque random 256-bit, stored hashed, 7 days, rotation on use, reuse detection revokes the whole family |
| JWKS | `GET /api/auth/.well-known/jwks.json` |
| Events published | `user.registered`, `user.verified`, `user.suspended` |
| Events consumed | `admin.user_suspended`, `mentor.application_approved` (adds role MENTOR) |

Endpoints: see 12.4.

## 10.4 user-service (profiles + files)
**Responsibility:** profiles, availability, privacy, notification preferences, blocks, and **file upload/download** (avatars, chat attachments, mentor documents).

| Item | Detail |
|---|---|
| Entities | `Profile`, `Department`, `Availability`, `AvailabilityException`, `PrivacySetting`, `NotificationPreference`, `BlockedUser`, `FileObject` |
| File module | MinIO buckets `avatars`, `attachments`, `mentor-docs`; size limit per type (avatar 2 MB, attachment 5 MB, mentor doc 10 MB); MIME whitelist; random object keys; checksum; pre-signed download URL (5 min) |
| Events published | `profile.updated`, `availability.updated` |
| Events consumed | `user.verified` (creates blank profile), `user.suspended` |

## 10.5 skill-service
**Responsibility:** skill offerings, learning needs, taxonomy, search, verification status, bookmarks, trending.

| Item | Detail |
|---|---|
| Entities | `SkillCategory`, `Skill`, `SkillOffer`, `LearningNeed`, `SkillTag`, `SkillProof`, `SkillVerification`, `Bookmark` |
| Search | MySQL FULLTEXT; abstraction `SkillSearchPort` so Elasticsearch can replace it later |
| Suggestions | Trending offers and "suggested teachers" query as in 15.1 |
| Events published | `skill.offer_created`, `skill.offer_updated`, `skill.need_created`, `skill.verified` |
| Events consumed | `reputation.updated` (updates `avg_rating`), `session.completed` (increments `sessions_count`) |
| Rules | Max 10 active offers per student; title 5–80 chars; description ≤ 2,000 chars; rate within the policy band for the level |

## 10.6 exchange-service (requests + scheduling)
**Responsibility:** the exchange request state machine **and** scheduling (free slots, proposals, bookings, reschedule, ICS, reminders).

| Item | Detail |
|---|---|
| Module `request` | Entities `ExchangeRequest`, `ExchangeStatusHistory`, `CounterProposal`; state machine from 7.2; expiry job every 10 minutes (ShedLock) |
| Module `scheduling` | Entities `SlotProposal`, `Booking`, `RescheduleLog`, `ReminderJob`. Slot length 30/45/60/90 min; 10-min buffer; max 2 reschedules; no booking in the past or less than 1 h ahead; conflict check inside a transaction with a lock on the user's availability row |
| Calls (sync) | user-service (availability, block check), skill-service (offer validation), credit-service (balance pre-check/estimate) |
| Events published | `exchange.requested`, `exchange.accepted`, `exchange.declined`, `exchange.expired`, `exchange.cancelled`, `schedule.slot_confirmed`, `schedule.rescheduled`, `schedule.cancelled`, `schedule.reminder_due` |
| Events consumed | `availability.updated`, `mentorship.office_hour_booked` (creates an `OFFICE_HOUR` booking) |
| Internal flow | `accept` → scheduling module creates slot proposals **in the same service** (no network hop) → `slot_confirmed` → request becomes `SCHEDULED` → event `schedule.slot_confirmed` to session-service |

## 10.7 session-service (video + reviews)
**Responsibility:** session lifecycle, Jitsi room and join tokens, presence heartbeats, completion confirmation, no-show detection, **reviews and reputation**.

| Item | Detail |
|---|---|
| Module `session` | Entities `Session`, `SessionParticipant`, `SessionEvent`, `SessionNote`. Room name `educhain-{tenant}-{sessionId}-{randomSuffix}`. `GET /api/sessions/{id}/join-token` returns a 10-minute Jitsi JWT (teacher is moderator). Adapter `VideoProvider` with `JitsiVideoProvider` (Agora later). Jobs: `NoShowDetectionJob` (1 min), `AutoCompleteJob` (15 min) |
| Module `review` | Entities `Review`, `ReputationScore`. One review per participant per session, editable for 24 h; rating 1–5 + tags + comment. Reputation = Bayesian average `(C·m + Σratings)/(C + n)` with `C=5`, `m=4.0`, plus reliability = completed / (completed + no-shows) |
| Events published | `session.started`, `session.completed`, `session.no_show`, `session.disputed`, `review.submitted`, `reputation.updated` |
| Events consumed | `schedule.slot_confirmed` (creates the session), `schedule.reminder_due` |

## 10.8 credit-service (wallet + leaderboard)
**Responsibility:** wallet, immutable double-entry ledger, escrow, rewards, caps, disputes, policy versions, **campus leaderboard**. This is the most correctness-critical service.

| Item | Detail |
|---|---|
| Entities | `Wallet`, `LedgerEntry`, `Escrow`, `CreditPolicy`, `CreditDispute`, `CreditAdjustment` |
| Principles | Balances derive from the ledger and are cached in `Wallet.balance` (optimistic locking `@Version`). Ledger rows are never updated or deleted. Every operation needs an `idempotencyKey` |
| Operations | `grantWelcomeBonus`, `holdEscrow`, `releaseEscrow`, `settleSession`, `refundEscrow`, `penalize`, `adminAdjust`, `monthlyDecay` |
| Leaderboard module | Redis sorted sets: `lb:global:{yyyymm}`, `lb:dept:{id}:{yyyymm}`, `lb:skill:{id}`; score = credits earned / hours taught; endpoint `/api/credits/leaderboard`; rebuilt from the ledger if Redis is empty |
| Events published | `credit.escrow_held`, `credit.settled`, `credit.refunded`, `credit.low_balance` |
| Events consumed | `user.verified` (welcome bonus), `exchange.accepted` (hold), `exchange.cancelled` (release), `session.completed` (settle), `session.no_show` (refund/penalize), `review.submitted` (quality multiplier, leaderboard) |

## 10.9 mentorship-service
**Responsibility:** the Mentor Portal's backend.

| Item | Detail |
|---|---|
| Entities | `MentorApplication`, `MentorProfile`, `OfficeHourSlot`, `Mentorship`, `Goal`, `Milestone`, `CheckIn`, `ActionItem`, `MentorNote`, `VerificationTask` |
| Calls | user-service (profile), skill-service (stamp verification result), exchange-service (via events for office-hour booking) |
| Events published | `mentor.application_submitted`, `mentor.application_approved`, `mentor.application_rejected`, `mentorship.started`, `mentorship.completed`, `mentorship.office_hour_booked`, `mentorship.check_in_due` |
| Rules | Max active mentees per mentor (default 5); a mentorship needs at least one goal; office-hour capacity enforced; mentors earn non-spendable **mentor points** per completed session; mentor sessions cost mentees no credits |
| Skill verification | Mentor sees the queue, may assign a `VerificationTask`, and submits the decision; the service calls skill-service to set `verified_level`, `verified_by`, `verified_until` and publishes `skill.verified` through skill-service |

## 10.10 communication-service (chat + notifications)
**Responsibility:** all real-time and asynchronous communication to users.

| Item | Detail |
|---|---|
| Module `chat` | MongoDB collections `conversations`, `messages`; Redis presence. REST for history; WebSocket (STOMP) at `/ws` with `/app/chat.send`, `/topic/conversation.{id}`, `/user/queue/notifications`. A conversation links two users to a request/session/mentorship; blocked users cannot message; message ≤ 2,000 chars; basic profanity filter; attachments referenced by file id from user-service; rate limit 20 messages / 10 s |
| Module `notification` | MongoDB `notifications` (feed). Channels: IN_APP (stored + WebSocket push) and EMAIL (Spring Mail + Thymeleaf templates). Consumes the events listed in 15.4 and maps `eventType → template + channel + audience`. Preferences and quiet hours, daily digest, de-duplication, retry with exponential backoff, dead-letter queue |
| Events published | `chat.message_sent` (used internally to trigger offline notification) |

## 10.11 admin-service (moderation + analytics)
**Responsibility:** back-office orchestration and reporting.

| Item | Detail |
|---|---|
| Entities | `Report`, `ModerationAction`, `AuditLog`, `Announcement`, `SystemSetting`, `EventFact`, `DailyMetric` |
| Moderation | Report queue, actions (warn, hide content, suspend, ban), user management, mentor application approval, taxonomy management (calls skill-service), credit policy and adjustments (calls credit-service) |
| Audit rule | Every mutating admin call writes an `AuditLog` row (`actor`, `action`, `target`, `before`, `after`, `ip`, `timestamp`) |
| Analytics module | Consumes domain events into `event_fact`; a nightly job builds `daily_metrics`. Metrics: DAU/MAU, registrations, requests per day, acceptance rate, session completion rate, no-show rate, average rating, credits minted/spent, top skills, department engagement, mentor load |
| Calls | auth-service (suspend), skill-service (hide content, taxonomy), credit-service (policy/adjust), mentorship-service (approve mentors) |

## 10.12 Service dependency summary (synchronous calls)

| Caller ↓ / Callee → | auth | user | skill | exchange | session | credit | mentorship |
|---|---|---|---|---|---|---|---|
| exchange | | ✔ (availability, block) | ✔ (offer) | | | ✔ (balance, estimate) | |
| session | | ✔ | | ✔ (booking info) | | | |
| mentorship | | ✔ | ✔ (verification) | | | | |
| communication | | ✔ (block, prefs) | | | | | |
| admin | ✔ | ✔ | ✔ | | | ✔ | ✔ |

Avoid synchronous cycles. If a cycle appears, replace one direction with an event.

## 10.13 Event catalogue (RabbitMQ)

- Exchange: `educhain.events` (topic). Routing key `<domain>.<event>` (e.g., `session.completed`).
- Each consumer has its own durable queue `<service>.<domain>.<event>.q` with a dead-letter queue `.dlq`.
- Message envelope:

```json
{
  "eventId": "uuid",
  "eventType": "session.completed",
  "occurredAt": "2026-11-27T10:15:30Z",
  "tenantId": 1,
  "correlationId": "uuid",
  "producer": "session-service",
  "payload": { }
}
```

- Consumers de-duplicate by `eventId` (table `processed_event`).
- Producers use the **transactional outbox**: write the event to `outbox_event` in the same DB transaction; a relay job publishes it to RabbitMQ.

Key payloads:

| Event | Payload fields |
|---|---|
| `exchange.accepted` | `requestId, teacherId, learnerId, skillOfferId, estimatedMinutes, creditAmount` |
| `schedule.slot_confirmed` | `bookingId, requestId, teacherId, learnerId, startAt, endAt, type` |
| `session.completed` | `sessionId, teacherId, learnerId, durationMinutes, requestId, confirmedBy[]` |
| `session.no_show` | `sessionId, absentUserId, presentUserId` |
| `credit.settled` | `sessionId, teacherId, learnerId, amount, bonus` |
| `review.submitted` | `reviewId, sessionId, reviewerId, revieweeId, rating` |
| `reputation.updated` | `userId, bayesianScore, ratingCount` |
| `skill.verified` | `skillOfferId, ownerId, verifierId, level, expiresAt` |
| `mentor.application_approved` | `applicationId, userId, expertiseAreas[]` |

---

# 11. Data Model

Conventions: `id BIGINT AUTO_INCREMENT PK`; `tenant_id BIGINT NOT NULL DEFAULT 1`; `created_at`, `updated_at` as `DATETIME(3)` in UTC; soft delete via `deleted_at` where noted; `VARCHAR` lengths shown; enums stored as `VARCHAR(30)` with a CHECK constraint. Foreign keys are only **within** a service schema. Cross-service references are plain `BIGINT` columns (e.g., `user_id`) with an index.

## 11.1 auth-service (`educhain_auth`)

| Table | Columns | Indexes / constraints |
|---|---|---|
| `users` | id, tenant_id, email (VARCHAR 190), password_hash (60), status (`PENDING_VERIFICATION`,`ACTIVE`,`SUSPENDED`,`DELETED`), primary_portal (`STUDENT`,`MENTOR`,`ADMIN`), email_verified_at, failed_attempts, locked_until, last_login_at, two_factor_enabled | UNIQUE(tenant_id, email) |
| `roles` | id, name (`STUDENT`,`MENTOR`,`FACULTY_MENTOR`,`ADMIN`,`SUPER_ADMIN`) | UNIQUE(name) |
| `user_roles` | user_id, role_id | PK(user_id, role_id) |
| `refresh_tokens` | id, user_id, token_hash (64), family_id (UUID), portal, device_info, expires_at, revoked_at, replaced_by | INDEX(user_id), UNIQUE(token_hash) |
| `otp_tokens` | id, user_id, purpose (`EMAIL_VERIFY`,`LOGIN_2FA`), code_hash, expires_at, attempts, consumed_at | INDEX(user_id, purpose) |
| `password_reset_tokens` | id, user_id, token_hash, expires_at, used_at | UNIQUE(token_hash) |
| `totp_secrets` | user_id PK, secret_encrypted, confirmed_at, recovery_codes_hash | |
| `login_attempts` | id, email, ip, portal, success, created_at | INDEX(email, created_at) |
| `allowed_domains` | id, tenant_id, domain (e.g., `college.edu.in`), portal_scope | UNIQUE(tenant_id, domain) |
| `outbox_event` / `processed_event` | standard (see 10.22) | |

## 11.2 user-service (`educhain_user`)

| Table | Key columns |
|---|---|
| `profiles` | user_id (unique), full_name, display_name, department_id, year_of_study (1–5), enrollment_no (nullable, encrypted), bio (500), avatar_file_id, linkedin_url, github_url, portfolio_url, languages (JSON), timezone, profile_completeness (0–100), reliability_score |
| `departments` | id, tenant_id, name, code |
| `availability` | id, user_id, day_of_week (1–7), start_time, end_time, mode (`ONLINE`,`CAMPUS`,`BOTH`) |
| `availability_exceptions` | id, user_id, date, start_time, end_time, type (`BLOCKED`,`EXTRA`) |
| `privacy_settings` | user_id, show_email, show_year, show_credits, show_in_leaderboard, searchable |
| `notification_preferences` | user_id, channel, event_group, enabled, quiet_start, quiet_end |
| `blocked_users` | id, blocker_id, blocked_id, created_at; UNIQUE(blocker_id, blocked_id) |

## 11.3 skill-service (`educhain_skill`)

| Table | Key columns |
|---|---|
| `skill_categories` | id, tenant_id, name, slug, parent_id, icon, sort_order |
| `skills` | id, category_id, name, slug, aliases (JSON), status (`ACTIVE`,`PENDING`,`MERGED`), merged_into_id |
| `skill_offers` | id, tenant_id, owner_id, skill_id, title, description, level (`BEGINNER`,`INTERMEDIATE`,`ADVANCED`), mode, credit_rate_per_hour, session_length_options (JSON), status (`ACTIVE`,`PAUSED`,`HIDDEN`,`DELETED`), verified_level, verified_by, verified_until, avg_rating, sessions_count, created_at |
| `learning_needs` | id, owner_id, skill_id, title, description, desired_level, urgency (`LOW`,`MEDIUM`,`HIGH`), budget_credits, status |
| `skill_tags`, `offer_tags` | tag master and join table |
| `skill_proofs` | id, offer_id, type (`LINK`,`FILE`,`CERTIFICATE`,`PROJECT`), url_or_file_id, description |
| `skill_verifications` | id, offer_id, requested_at, assigned_mentor_id, status (`REQUESTED`,`IN_REVIEW`,`VERIFIED`,`NEEDS_EVIDENCE`,`REJECTED`), level, remarks, decided_at |
| `bookmarks` | id, user_id, offer_id; UNIQUE(user_id, offer_id) |

Indexes: FULLTEXT(`skill_offers.title`, `skill_offers.description`); INDEX(skill_id, status); INDEX(owner_id, status).

## 11.4 exchange-service (`educhain_exchange`)

| Table | Key columns |
|---|---|
| `exchange_requests` | id, tenant_id, requester_id (learner), provider_id (teacher), offer_id, type (`LEARN`,`SWAP`,`MENTOR`), message (500), estimated_minutes, credit_amount, swap_offer_id (nullable), status, expires_at, accepted_at, version |
| `exchange_status_history` | id, request_id, from_status, to_status, actor_id, reason, created_at |
| `counter_proposals` | id, request_id, proposer_id, proposed_minutes, proposed_credit, note, status |

## 11.5 exchange-service – scheduling tables (same schema `educhain_exchange`)

| Table | Key columns |
|---|---|
| `slot_proposals` | id, request_id, proposer_id, start_at, end_at, status (`PROPOSED`,`ACCEPTED`,`REJECTED`,`EXPIRED`) |
| `bookings` | id, request_id, teacher_id, learner_id, start_at, end_at, mode, meeting_type (`PEER`,`OFFICE_HOUR`,`VERIFICATION`), status (`CONFIRMED`,`CANCELLED`,`COMPLETED`), reschedule_count |
| `reschedule_log` | id, booking_id, old_start, new_start, by_user_id, reason |
| `reminder_jobs` | id, booking_id, remind_at, type (`H24`,`H1`,`M10`), sent_at |
Constraint: no overlapping `CONFIRMED` bookings for the same teacher or learner (check in service inside a transaction with pessimistic lock on user availability row; also a DB-level generated-column exclusion pattern if desired).

## 11.6 session-service (`educhain_session`)

| Table | Key columns |
|---|---|
| `sessions` | id, tenant_id, booking_id (unique), request_id, teacher_id, learner_id, room_name, scheduled_start, scheduled_end, actual_start, actual_end, effective_minutes, status, no_show_user_id, provider (`JITSI`,`AGORA`) |
| `session_participants` | id, session_id, user_id, role (`TEACHER`,`LEARNER`,`MENTOR`,`MENTEE`), first_join_at, last_leave_at, total_seconds, confirmed_at |
| `session_events` | id, session_id, user_id, type (`JOIN`,`LEAVE`,`HEARTBEAT`), at |
| `session_notes` | id, session_id, author_id, content, visibility (`BOTH`,`PRIVATE`) |

## 11.7 credit-service (`educhain_credit`)

| Table | Key columns |
|---|---|
| `wallets` | id, user_id (unique), balance (DECIMAL 12,2), escrow_held (DECIMAL 12,2), lifetime_earned, lifetime_spent, version |
| `ledger_entries` | id, wallet_id, entry_type (`WELCOME_BONUS`,`ESCROW_HOLD`,`ESCROW_RELEASE`,`TEACH_EARN`,`LEARN_SPEND`,`QUALITY_BONUS`,`PENALTY`,`DECAY`,`ADMIN_ADJUST`,`REFUND`), amount (signed), balance_after, related_type, related_id, idempotency_key (unique), description, created_at |
| `escrows` | id, request_id/session_id, payer_wallet_id, payee_wallet_id, amount, status (`HELD`,`SETTLED`,`REFUNDED`), created_at, settled_at |
| `credit_policies` | id, version, effective_from, welcome_bonus, base_rate_per_hour, min_rate, max_rate, quality_multiplier_json, monthly_earn_cap, monthly_decay_percent, cancellation_penalty, active |
| `credit_disputes` | id, session_id, raised_by, reason, status (`OPEN`,`RESOLVED`), resolution, resolved_by, resolved_at |

Rules of the ledger: sum of all `ledger_entries.amount` for a wallet **must equal** `wallets.balance + wallets.escrow_held`'s relevant components (a nightly reconciliation job verifies and raises an alert on mismatch).

## 11.8 session-service – review tables (same schema `educhain_session`)

| Table | Key columns |
|---|---|
| `reviews` | id, session_id, reviewer_id, reviewee_id, role_of_reviewee, rating (1–5), comment (1,000), tags (JSON), is_public, status (`VISIBLE`,`HIDDEN`), edited_until; UNIQUE(session_id, reviewer_id) |
| `reputation_scores` | user_id PK, rating_count, rating_sum, bayesian_score, completed_sessions, no_shows, reliability, updated_at |

## 11.9 mentorship-service (`educhain_mentorship`)

| Table | Key columns |
|---|---|
| `mentor_applications` | id, user_id, type (`SENIOR_STUDENT`,`ALUMNI`,`FACULTY`,`TA`,`CLUB_LEAD`), year_or_designation, expertise_areas (JSON), achievements, proof_file_ids (JSON), motivation, status (`SUBMITTED`,`UNDER_REVIEW`,`APPROVED`,`REJECTED`), reviewed_by, review_note |
| `mentor_profiles` | user_id PK, headline, expertise_areas (JSON), mentoring_style, languages (JSON), max_active_mentees, accepting_mentees, mentor_points, total_hours, rating |
| `office_hour_slots` | id, mentor_id, weekday or specific_date, start_time, end_time, capacity, mode, topic, recurring |
| `mentorships` | id, mentor_id, mentee_id, status, started_at, ended_at, outcome_summary |
| `goals` | id, mentorship_id, title, description, target_date, status |
| `milestones` | id, goal_id, title, due_date, completed_at |
| `check_ins` | id, mentorship_id, week_no, mood (1–5), progress_text, blockers, mentor_feedback |
| `action_items` | id, mentorship_id, title, assigned_to, due_date, status |
| `mentor_notes` | id, mentorship_id, author_id, content, visibility |
| `verification_tasks` | id, verification_id, mentor_id, task_description, due_at, submission_url, outcome |

## 11.10 admin-service (`educhain_admin`)

`reports` (id, reporter_id, target_type [`USER`,`SKILL_OFFER`,`MESSAGE`,`REVIEW`], target_id, reason_code, description, evidence_file_ids, status, assigned_to), `moderation_actions` (id, report_id, action [`WARN`,`HIDE`,`SUSPEND_1D`,`SUSPEND_7D`,`SUSPEND_30D`,`BAN`,`DISMISS`], note, actor_id), `audit_logs` (id, actor_id, actor_role, action, target_type, target_id, before_json, after_json, ip, user_agent, created_at), `announcements` (id, title, body, audience, publish_at, expires_at), `system_settings` (key, value_json, updated_by).

## 11.11 communication-service – chat (MongoDB)

```json
// conversations
{ "_id": "ObjectId", "tenantId": 1, "type": "DIRECT|GROUP", "participantIds": [101, 205],
  "contextType": "REQUEST|SESSION|MENTORSHIP", "contextId": 55,
  "lastMessage": { "senderId": 101, "text": "...", "at": "ISODate" }, "unread": { "101": 0, "205": 3 },
  "createdAt": "ISODate" }
// messages
{ "_id": "ObjectId", "conversationId": "ObjectId", "senderId": 101, "text": "Hi!",
  "attachments": [{ "fileId": "uuid", "name": "notes.pdf", "size": 120000, "mime": "application/pdf" }],
  "readBy": [101], "createdAt": "ISODate", "deleted": false }
```
Indexes: `messages(conversationId, createdAt desc)`, `conversations(participantIds, updatedAt desc)`. TTL policy per retention setting.

## 11.12 communication-service – notifications (MongoDB)

```json
{ "_id": "ObjectId", "userId": 101, "type": "EXCHANGE_ACCEPTED", "title": "Request accepted",
  "body": "Riya accepted your request for Figma basics", "deepLink": "/requests/55",
  "channelStatus": { "IN_APP": "DELIVERED", "EMAIL": "SENT" }, "readAt": null, "createdAt": "ISODate" }
```

## 11.13 Other storage in merged services

- **credit-service – leaderboard:** no extra tables. Rankings are Redis sorted sets (`lb:global:{yyyymm}`, `lb:dept:{id}:{yyyymm}`) updated from `credit.settled` and `review.submitted` events and rebuilt from the ledger if Redis is empty.
- **user-service – files:** `file_objects` (id UUID, owner_id, bucket, object_key, mime, size, checksum, status, created_at). Buckets: `avatars`, `attachments`, `mentor-docs`.
- **admin-service – analytics:** `event_fact` (event_id, type, user_id, occurred_at, dims JSON) and `daily_metrics` (date, metric, dimension, value), filled by event consumers and a nightly job.
- **skill-service – trending:** computed by query (requests per skill in the last 7 days); no extra tables.

## 11.14 Sample Flyway migration (for the agent to imitate)

```sql
-- V1__create_skill_tables.sql (skill-service)
CREATE TABLE skill_categories (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL DEFAULT 1,
  name VARCHAR(80) NOT NULL,
  slug VARCHAR(100) NOT NULL,
  parent_id BIGINT NULL,
  icon VARCHAR(50) NULL,
  sort_order INT NOT NULL DEFAULT 0,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE KEY uq_cat_slug (tenant_id, slug),
  CONSTRAINT fk_cat_parent FOREIGN KEY (parent_id) REFERENCES skill_categories(id)
) ENGINE=InnoDB;

CREATE TABLE skill_offers (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL DEFAULT 1,
  owner_id BIGINT NOT NULL,
  skill_id BIGINT NOT NULL,
  title VARCHAR(80) NOT NULL,
  description TEXT NOT NULL,
  level VARCHAR(20) NOT NULL,
  mode VARCHAR(10) NOT NULL DEFAULT 'ONLINE',
  credit_rate_per_hour DECIMAL(6,2) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  verified_level VARCHAR(20) NULL,
  verified_by BIGINT NULL,
  verified_until DATETIME NULL,
  avg_rating DECIMAL(3,2) NOT NULL DEFAULT 0,
  sessions_count INT NOT NULL DEFAULT 0,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY ix_offer_skill (skill_id, status),
  KEY ix_offer_owner (owner_id, status),
  FULLTEXT KEY ft_offer (title, description)
) ENGINE=InnoDB;
```

---

# 12. API Design

## 12.1 Standard response envelope

```json
{
  "success": true,
  "data": { },
  "meta": { "page": 0, "size": 20, "totalElements": 134, "totalPages": 7 },
  "timestamp": "2026-11-27T10:15:30Z",
  "correlationId": "b1f6-..."
}
```

## 12.2 Standard error format

```json
{
  "success": false,
  "error": {
    "code": "REQUEST_EXPIRED",
    "message": "This request has expired.",
    "details": [ { "field": "slotId", "issue": "must not be null" } ]
  },
  "timestamp": "...",
  "correlationId": "..."
}
```

Error codes (shared enum in `common-core`): `VALIDATION_ERROR`, `UNAUTHORIZED`, `FORBIDDEN`, `WRONG_PORTAL`, `NOT_FOUND`, `CONFLICT`, `REQUEST_EXPIRED`, `INSUFFICIENT_CREDITS`, `SLOT_UNAVAILABLE`, `USER_BLOCKED`, `ACCOUNT_LOCKED`, `OTP_INVALID`, `OTP_EXPIRED`, `RATE_LIMITED`, `DOMAIN_NOT_ALLOWED`, `MENTOR_NOT_APPROVED`, `INTERNAL_ERROR`.

HTTP mapping: 400 validation, 401 auth, 403 forbidden/wrong portal, 404, 409 conflict/state errors, 422 business rule, 429 rate limit, 500 unexpected.

## 12.3 Conventions

- Base path `/api/<domain>/...`; plural nouns; versioning by header `X-API-Version: 1` (default) so URLs stay stable.
- Pagination: `?page=0&size=20&sort=createdAt,desc`.
- Dates in ISO-8601 UTC.
- IDs are numeric (`Long`) in JSON; file IDs are UUID strings.
- Every response carries `X-Correlation-Id`.
- Authorization column below uses: `Public`, `Auth` (any logged-in), `STU` (student portal token), `MEN` (mentor portal token), `ADM` (admin portal token).

## 12.4 auth-service endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/auth/student/register` | Public | `{fullName, email, password, departmentId, year}` → 201, sends OTP |
| POST | `/api/auth/student/login` | Public | `{email, password}` → `{accessToken, expiresIn, user}`; sets refresh cookie |
| POST | `/api/auth/mentor/register` | Public | Same as student but creates account with `primary_portal=MENTOR` and status PENDING mentor approval |
| POST | `/api/auth/mentor/login` | Public | Mentor portal login |
| POST | `/api/auth/admin/login` | Public | Step 1 password; returns `{twoFactorRequired:true, challengeId}` |
| POST | `/api/auth/admin/login/2fa` | Public | `{challengeId, code}` → tokens |
| POST | `/api/auth/verify-otp` | Public | `{email, code}` |
| POST | `/api/auth/resend-otp` | Public | `{email}` (rate-limited) |
| POST | `/api/auth/refresh` | Cookie | Rotates refresh token, returns new access token |
| POST | `/api/auth/logout` | Auth | Revokes current refresh token |
| POST | `/api/auth/logout-all` | Auth | Revokes all |
| POST | `/api/auth/forgot-password` | Public | Always returns 202 (no user enumeration) |
| POST | `/api/auth/reset-password` | Public | `{token, newPassword}` |
| POST | `/api/auth/change-password` | Auth | |
| POST | `/api/auth/2fa/setup` / `/2fa/confirm` | Auth | TOTP |
| GET | `/api/auth/.well-known/jwks.json` | Public | Public keys |

## 12.5 user-service endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/users/me` | Auth | Own profile |
| PUT | `/api/users/me` | Auth | Update profile |
| POST | `/api/users/me/avatar` | Auth | Upload (via user-service id) |
| GET | `/api/users/{id}` | Auth | Public profile (respecting privacy) |
| GET | `/api/users/me/availability` | Auth | |
| PUT | `/api/users/me/availability` | Auth | Replace weekly slots |
| POST | `/api/users/me/availability/exceptions` | Auth | |
| GET/PUT | `/api/users/me/privacy` | Auth | |
| GET/PUT | `/api/users/me/notification-preferences` | Auth | |
| POST | `/api/users/{id}/block` / DELETE | Auth | |
| GET | `/api/departments` | Public | |

## 12.6 skill-service endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/skills/categories` | Public/Auth | Tree |
| GET | `/api/skills/offers` | Auth | Search: `q, categoryId, level, department, minRating, verifiedOnly, availableOn, sort` |
| POST | `/api/skills/offers` | Auth | Create offer |
| GET | `/api/skills/offers/{id}` | Auth | Detail incl. reviews summary |
| PUT/DELETE | `/api/skills/offers/{id}` | Owner | |
| PATCH | `/api/skills/offers/{id}/status` | Owner | pause/resume |
| GET/POST | `/api/skills/needs` | Auth | Learning needs |
| POST | `/api/skills/offers/{id}/proofs` | Owner | |
| POST | `/api/skills/offers/{id}/verification-requests` | Owner | Ask for verification |
| GET | `/api/skills/verification-requests` | MEN | Queue for mentors |
| POST | `/api/skills/verification-requests/{id}/decision` | MEN | `{outcome, level, remarks}` |
| POST/DELETE | `/api/skills/offers/{id}/bookmark` | STU/MEN | |
| GET | `/api/skills/trending` | Auth | |

## 12.7 exchange-service endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/exchanges` | Auth | Create request `{offerId, message, estimatedMinutes, swapOfferId?}` |
| GET | `/api/exchanges?role=sent|received&status=` | Auth | |
| GET | `/api/exchanges/{id}` | Participant | with history |
| POST | `/api/exchanges/{id}/accept` | Provider | `{slotId or proposedSlots[]}` |
| POST | `/api/exchanges/{id}/decline` | Provider | `{reason}` |
| POST | `/api/exchanges/{id}/counter` | Provider | |
| POST | `/api/exchanges/{id}/cancel` | Participant | |

## 12.8 exchange-service – scheduling endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/schedule/free-slots?userId=&from=&to=&durationMin=` | Auth | Computed free slots |
| POST | `/api/schedule/proposals` | Participant | Propose slots |
| POST | `/api/schedule/proposals/{id}/accept` | Participant | → booking |
| POST | `/api/schedule/bookings/{id}/reschedule` | Participant | |
| POST | `/api/schedule/bookings/{id}/cancel` | Participant | |
| GET | `/api/schedule/bookings/me?from=&to=` | Auth | Calendar view |
| GET | `/api/schedule/bookings/{id}/ics` | Participant | ICS file |

## 12.9 session-service endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/sessions/me?status=` | Auth | |
| GET | `/api/sessions/{id}` | Participant | |
| GET | `/api/sessions/{id}/join-token` | Participant | Allowed from 10 min before start |
| POST | `/api/sessions/{id}/heartbeat` | Participant | Every 30 s |
| POST | `/api/sessions/{id}/leave` | Participant | |
| POST | `/api/sessions/{id}/confirm` | Participant | Confirms completion |
| POST | `/api/sessions/{id}/dispute` | Participant | `{reason}` |
| POST/GET | `/api/sessions/{id}/notes` | Participant | |

## 12.10 credit-service endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/credits/wallet` | Auth | `{balance, escrowHeld, lifetimeEarned, lifetimeSpent}` |
| GET | `/api/credits/ledger?page=` | Auth | Own history |
| GET | `/api/credits/estimate?offerId=&minutes=` | Auth | Price preview |
| POST | `/api/credits/disputes` | Participant | |
| GET | `/api/admin/credits/policies` | ADM | |
| POST | `/api/admin/credits/policies` | ADM | New version |
| POST | `/api/admin/credits/adjustments` | ADM | `{userId, amount, reason}` audited |
| GET | `/api/admin/credits/disputes` / `POST .../{id}/resolve` | ADM | |

Internal (service-to-service, not exposed via the gateway): `POST /internal/credits/hold`, `/release`, `/settle`, `/refund` — protected by an internal service token (mTLS or signed JWT with `aud=internal`).

## 12.11 review, chat, notification and leaderboard endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/reviews` | Participant | `{sessionId, rating, comment, tags}` |
| GET | `/api/reviews/users/{userId}` | Auth | Paged reviews + aggregate |
| GET | `/api/reviews/pending` | Auth | Sessions I still must review |
| GET | `/api/chat/conversations` | Auth | |
| GET | `/api/chat/conversations/{id}/messages?before=` | Participant | |
| POST | `/api/chat/conversations` | Auth | Start / get conversation by context |
| WS | `/ws` (STOMP) | Auth (JWT in connect header) | Send to `/app/chat.send`; subscribe `/topic/conversation.{id}`, `/user/queue/notifications` |
| GET | `/api/notifications?unreadOnly=` | Auth | |
| POST | `/api/notifications/{id}/read` / `/read-all` | Auth | |
| GET | `/api/credits/leaderboard?scope=global|department|skill&period=month|all&limit=50` | Auth | |

## 12.12 mentorship-service endpoints (Mentor Portal heavy)

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/mentorship/applications` | MEN (pending) | Submit application |
| GET | `/api/mentorship/applications/me` | MEN | Status |
| GET | `/api/mentorship/mentors` | Auth | Browse approved mentors (filters: expertise, availability, rating) |
| GET | `/api/mentorship/mentors/{id}` | Auth | |
| PUT | `/api/mentorship/mentors/me/profile` | MEN | |
| POST/GET/DELETE | `/api/mentorship/office-hours` | MEN | Manage slots |
| POST | `/api/mentorship/office-hours/{slotId}/book` | STU/MEN | |
| POST | `/api/mentorship/requests` | STU | Request a mentor with goal brief |
| GET | `/api/mentorship/requests/incoming` | MEN | |
| POST | `/api/mentorship/requests/{id}/accept|decline` | MEN | |
| GET | `/api/mentorship/mentorships/me` | Auth | |
| POST | `/api/mentorship/mentorships/{id}/goals` / `milestones` / `check-ins` / `action-items` / `notes` | Participant | |
| POST | `/api/mentorship/mentorships/{id}/complete` | MEN | Outcome report |
| GET | `/api/mentorship/mentors/me/impact` | MEN | Impact stats |

## 12.13 admin, analytics and file endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/admin/users?q=&status=&role=` | ADM | |
| POST | `/api/admin/users/{id}/suspend|reactivate|role` | ADM | Audited |
| GET | `/api/admin/mentor-applications` / POST `.../{id}/approve|reject` | ADM | |
| GET | `/api/admin/reports` / POST `.../{id}/action` | ADM | |
| CRUD | `/api/admin/taxonomy/categories` / `skills` / `merge` | ADM | |
| CRUD | `/api/admin/announcements` | ADM | |
| GET | `/api/admin/audit-logs` | ADM | |
| GET | `/api/admin/analytics/overview?from=&to=` | ADM | KPI cards |
| GET | `/api/admin/analytics/timeseries?metric=&from=&to=&granularity=` | ADM | |
| GET | `/api/admin/analytics/top-skills`, `/departments`, `/mentors` | ADM | |
| POST | `/api/files` (multipart) | Auth | Returns `{fileId}` |
| GET | `/api/files/{id}/url` | Auth | Pre-signed URL |

## 12.14 Example payloads

Create exchange request:

```http
POST /api/exchanges
Authorization: Bearer <student-jwt>
Content-Type: application/json

{ "offerId": 412, "message": "I want to learn Figma auto-layout before my hackathon.",
  "estimatedMinutes": 60, "swapOfferId": 77 }
```

Response `201`:

```json
{ "success": true,
  "data": { "id": 9001, "status": "PENDING", "creditAmount": 6.0, "expiresAt": "2026-11-30T10:00:00Z" },
  "timestamp": "2026-11-27T10:00:00Z", "correlationId": "c0a8-..." }
```

---

# 13. Security Architecture

## 13.1 Authentication and portal separation

- **One identity service, three audiences.** Each login endpoint issues a token whose `aud` claim equals the portal. The gateway and every service check `aud` for portal-restricted routes. A student token cannot call `/api/mentorship/office-hours` (mentor-only); a mentor token cannot call `/api/admin/**`.
- Separate **frontends and origins** for the portals (`student.`, `mentor.`, `admin.` sub-domains in production), with CORS allow-lists per origin.
- Access token stored **in memory only** (not localStorage). Refresh token in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/auth/refresh`.
- Passwords: BCrypt cost 12 (or Argon2id). Minimum 10 characters, check against a small common-password list.
- JWT signing: RS256 key pair; private key only in auth-service; others fetch JWKS and cache for 10 minutes. Key rotation supported through `kid`.
- Refresh token **rotation with reuse detection**: reusing an old token revokes the whole family and forces re-login.
- Admin: mandatory TOTP 2FA; IP allow-list optional; short session (access 10 min, refresh 8 h).

## 13.2 Authorization

- Role-based access at endpoint level (`@PreAuthorize("hasRole('ADMIN') and @portal.is('admin')")`).
- **Ownership checks** at service layer for every resource (`resource.ownerId == currentUser.id`) — prevents IDOR.
- Mentor-only actions additionally require `mentor_profiles.status = APPROVED`.
- Internal service-to-service calls use a signed internal JWT (`aud=internal`, 60 s lifetime) and are not routable via the gateway.

## 13.3 Threat model summary (STRIDE-lite)

| Threat | Example | Mitigation |
|---|---|---|
| Spoofing | Fake university email | OTP verification, domain whitelist, optional college ID check by admin for mentors |
| Tampering | Modify credit amount in a request | Server computes all amounts; client values ignored; ledger immutable |
| Repudiation | "I never taught that session" | Session events + dual confirmation + audit logs |
| Information disclosure | Reading others' chats | Participant checks, no enumerable IDs for chat (UUID/ObjectId), pre-signed URLs |
| Denial of service | Spamming requests | Gateway rate limit, per-user daily request cap (20), CAPTCHA hooks |
| Elevation of privilege | Student calls mentor endpoints | Portal audience + role + approval status |
| Credit farming | Two friends trade sessions to inflate credits | See 14.5 anti-abuse rules |
| Harassment | Abusive messages | Report/block, moderation queue, keyword filter, admin sanctions |

## 13.4 OWASP Top 10 checklist for the agent

- Injection: only parameterised queries/JPA; never string-concatenate SQL.
- Broken access control: ownership checks + tests for 403 on every endpoint.
- Cryptographic failures: TLS everywhere in production; secrets in env; PII encrypted at rest where noted (enrollment number).
- Insecure design: state machine guards (see Chapter 7).
- Security misconfiguration: disable Actuator details publicly, remove default credentials, set secure headers (`Content-Security-Policy`, `X-Content-Type-Options`, `Referrer-Policy`) at the gateway.
- Vulnerable components: Dependabot + `mvn dependency-check`/`npm audit` in CI.
- Identification failures: lockout, 2FA, token rotation.
- Integrity failures: signed JWT, checksum of uploaded files.
- Logging failures: audit logs; never log passwords, tokens or OTPs.
- SSRF: no user-supplied URLs fetched server-side (link previews are client-side only).

## 13.5 Privacy and compliance

- Collect only what is needed; explicit consent screen at registration (terms + privacy policy).
- Users can export their data and request account deletion (anonymise profile, keep ledger with pseudonymised user id).
- Minors are not expected (university students) but the system must not expose contact details publicly.
- Session recordings are **disabled by default**; if ever enabled, they require explicit consent from both participants.
- Data residency: store in India-hosted infrastructure if the university requires.

---

# 14. Credit Economy Design

## 14.1 Principles

1. **Time-based:** 1 credit ≈ 10 minutes of high-quality teaching (configurable). A 60-minute session at base rate = 6 credits.
2. **Fair across skills:** rate per hour is within an admin-defined band by level (e.g., Beginner 4–6, Intermediate 5–8, Advanced 6–10 credits/hour).
3. **Quality-weighted:** rating and verification increase earnings slightly.
4. **No money:** credits cannot be bought or cashed out.
5. **Auditable:** immutable ledger; every transfer traceable to a session.

## 14.2 Default policy (version 1)

| Parameter | Value |
|---|---|
| Welcome bonus | 20 credits on first email verification |
| Base rate | 6 credits / hour |
| Allowed rate band | 4 – 10 credits / hour (by level) |
| Minimum billable session | 15 minutes; rounded to nearest 5 minutes |
| Quality multiplier | rating ≥ 4.5 → ×1.10; rating ≥ 4.0 → ×1.00; rating < 3.0 → ×0.80 (computed from the reviewer's rating of that session) |
| Verified-skill bonus | +10 % on earnings for verified offers |
| Monthly earn cap | 120 credits per user (prevents farming) |
| Monthly decay | 5 % of balance above 100 credits (encourages circulation) |
| Late cancellation (< 2 h) | learner loses 1 credit; teacher cancels late → teacher loses 2 credits and reliability point |
| No-show | no-show party loses 2 credits and reliability point; escrow refunded to the present party |
| Mentor sessions | **free for mentees** (mentors earn non-spendable *mentor points*); optional configuration to let mentors earn credits |

## 14.3 Escrow flow

```mermaid
sequenceDiagram
  participant EX as exchange-service
  participant CR as credit-service
  participant SE as session-service
  EX-->>CR: event exchange.accepted (amount, learnerId, teacherId)
  CR->>CR: holdEscrow(learner) [balance -= amount, escrow += amount]
  Note over CR: ledger: ESCROW_HOLD (idempotent)
  SE-->>CR: event session.completed (effectiveMinutes)
  CR->>CR: settle: recompute amount by effective minutes
  CR->>CR: teacher += amount*(multiplier) ; learner escrow cleared ; refund difference
  Note over CR: ledger: LEARN_SPEND, TEACH_EARN, QUALITY_BONUS
```

If the learner has insufficient balance at accept time, `exchange-service` blocks acceptance with `INSUFFICIENT_CREDITS`. A learner may offer a **swap** instead (mutual teaching, net amount zero); swap sessions are settled by netting both directions.

## 14.4 Settlement algorithm (pseudo-code)

```
settleSession(sessionId):
  s = loadSessionSnapshot(sessionId)               // minutes, teacher, learner, offerRate
  minutes = clamp(s.effectiveMinutes, 15, s.bookedMinutes)
  base = round2(offerRate * minutes / 60)
  mult = qualityMultiplier(latestRating) * (offerVerified ? 1.10 : 1.00)
  earn = min(base * mult, monthlyCapRemaining(teacher))
  txn:
    escrow = findEscrow(sessionId)  // status HELD
    learner.escrowHeld -= escrow.amount
    learner.balance += max(0, escrow.amount - base)   // refund over-hold
    teacher.balance += earn
    ledger(LEARN_SPEND, -base, learner); ledger(TEACH_EARN, +base, teacher); ledger(QUALITY_BONUS, earn-base, teacher)
    escrow.status = SETTLED
  publish credit.settled
```

All steps are within a single DB transaction; `idempotencyKey = "settle:" + sessionId`.

## 14.5 Anti-abuse rules

- Two accounts cannot earn credits from each other more than 3 times per 30 days (pair-limit).
- Sessions shorter than 15 effective minutes pay nothing.
- Sessions where one participant had < 70 % of the time connected are flagged for review.
- Suspicious patterns (same two users alternating sessions, many sessions with identical duration, same device/IP) generate an **abuse alert** in the admin queue.
- Admin can freeze a wallet.

---

# 15. Intelligence, Real-time and Communication Design

## 15.1 Matching and suggestions (MVP)

The full AI recommendation engine is **Future Scope** (Chapter 23). For v1.0 use simple, explainable logic inside `skill-service`:

- **Trending on campus:** offers with the most requests in the last 7 days.
- **Suggested teachers for a learning need:** query active offers whose `skill_id` matches the learner's need, sorted by `0.5 * rating + 0.3 * availabilityOverlap + 0.2 * levelFit`, showing the top 10 with a plain-text reason ("Teaches Spring Boot • 4 shared free hours this week • 4.8 rating").
- **Mentor suggestions:** `mentorship-service` filters approved mentors by expertise tag overlap with the mentee goal, accepting status and current load.
- Never use protected attributes (gender, religion, caste, etc.); keep reasons visible to users.

## 15.2 Chat

- Connect: client opens STOMP over WebSocket to `/ws` with `Authorization: Bearer <accessToken>` in the CONNECT frame; the gateway forwards upgrade requests; communication-service validates the token and binds `Principal`.
- Persist message first, then broadcast. If the recipient is offline (no presence key in Redis), publish `chat.message_sent` so communication-service sends an in-app/email digest.
- Delivery states: `SENT`, `DELIVERED`, `READ`. Typing indicator is ephemeral (not stored).
- Scale-out: use a RabbitMQ STOMP relay (or Redis pub/sub) so any chat instance can broadcast to any subscriber.
- Rate limit: 20 messages / 10 seconds per user.

## 15.3 Video sessions (Jitsi)

1. `session-service` creates a room name and marks the session `SCHEDULED`.
2. At join time the client calls `GET /api/sessions/{id}/join-token`. The service verifies participant + time window and returns `{domain, roomName, jwt}`.
3. The frontend embeds the **Jitsi IFrame API** with the JWT; the teacher is moderator.
4. A small heartbeat from the client every 30 s (while the iframe reports `videoConferenceJoined`) updates `session_participants.total_seconds`.
5. When both have left and confirmed (or after auto-complete), the saga continues to credits and reviews.
6. Config: `jitsi.domain`, `jitsi.app-id`, `jitsi.app-secret` (for self-hosted JWT). For dev, use the public `meet.jit.si` without JWT (flag `jitsi.jwt-enabled=false`).
7. Adapter pattern: `VideoProvider#createRoom`, `#issueToken`; Agora can be implemented later without touching controllers.

## 15.4 Notifications catalogue (minimum)

| Event | Recipient | Channels | Template key |
|---|---|---|---|
| `user.registered` | New user | Email | `OTP_VERIFY` |
| `exchange.requested` | Teacher | In-app, Email | `EXCHANGE_REQUESTED` |
| `exchange.accepted` / `declined` | Learner | In-app, Email | `EXCHANGE_ACCEPTED` |
| `schedule.slot_confirmed` | Both | In-app, Email (with ICS) | `SESSION_CONFIRMED` |
| `schedule.reminder_due` | Both | In-app, Email (24 h, 1 h), In-app (10 min) | `SESSION_REMINDER` |
| `session.no_show` | Both | In-app | `NO_SHOW` |
| `credit.settled` | Teacher, Learner | In-app | `CREDITS_UPDATED` |
| `review.submitted` | Reviewee | In-app | `NEW_REVIEW` |
| `mentor.application_approved/rejected` | Applicant | Email, In-app | `MENTOR_DECISION` |
| `mentorship.started` / `check_in_due` | Mentor, Mentee | In-app, Email | `MENTORSHIP_*` |
| `admin.announcement` | Audience | In-app, Email | `ANNOUNCEMENT` |
| `report.action_taken` | Reporter, target | Email | `MODERATION_RESULT` |

---

# 16. Frontend Architecture (Three Separate Portals)

## 16.1 Monorepo layout

```
frontend/
  package.json                (pnpm workspace root)
  pnpm-workspace.yaml
  packages/
    ui/                       shared design system (buttons, inputs, cards, modals, tables)
    api-client/               typed axios client, interceptors, error handling, generated from OpenAPI
    auth-lib/                 token store, refresh logic, route guards, useAuth()
    realtime/                 STOMP client + hooks (useChat, useNotifications)
    utils/                    date, formatting, validators (zod schemas)
  apps/
    student-portal/           Vite + React + TS + Tailwind
    mentor-portal/
    admin-portal/
```

Each app has its **own** `index.html`, theme, logo, login page and route tree; shared packages avoid duplication.

## 16.2 Visual identity (to make portals feel separate)

| Portal | Primary colour | Tone | Layout |
|---|---|---|---|
| Student | Indigo / violet | Friendly, playful, gamified | Top navbar + card-based dashboard |
| Mentor | Teal / emerald | Professional, calm | Left sidebar, calendar-centric |
| Admin | Slate / blue | Dense, data-first | Sidebar + tables + charts |

Support light/dark mode in all three. Use Tailwind design tokens in each `tailwind.config.ts`.

## 16.3 Student Portal – pages and routes

| Route | Page | Key components | Features |
|---|---|---|---|
| `/login`, `/register`, `/verify`, `/forgot` | Auth pages | Form, OTP input | FR-AU-* |
| `/` | Dashboard | UpcomingSessions, PendingRequests, CreditWidget, TrendingSkills | FR-DB-01 |
| `/explore` | Skill marketplace | SearchBar, FilterPanel, SkillCard grid, Pagination | FR-SK-05 |
| `/skills/:id` | Skill detail | TeacherCard, ReviewsList, AvailabilityPicker, RequestModal | FR-SK-06, FR-EX-01 |
| `/my-skills` | My offers & needs | OfferForm, NeedForm, VerificationStatus | FR-SK-01/02/04 |
| `/requests` | Requests (sent/received) | RequestTable, Timeline, Accept/Decline/Counter dialogs | FR-EX-* |
| `/schedule` | Calendar | CalendarView, SlotPicker, Reschedule dialog | FR-SC-* |
| `/sessions/:id` | Session room | JitsiEmbed, Notes, Chat side-panel, ConfirmDialog | FR-SE-* |
| `/chat` | Messages | ConversationList, ChatWindow | FR-CH-* |
| `/wallet` | Credits | BalanceCard, LedgerTable, EarnSpendChart | FR-CR-* |
| `/leaderboard` | Rankings | Tabs (campus/department/skill), Podium | FR-LB-01 |
| `/mentors` | Mentor directory | MentorCard, RequestMentorModal | FR-MN-01 |
| `/profile`, `/u/:id` | Profile | AvatarUpload, AvailabilityEditor, Badges | FR-PR-* |
| `/settings` | Privacy, notifications, security | | FR-PR-05 |
| `/notifications` | Notification centre | | FR-NT-01 |

## 16.4 Mentor Portal – pages and routes

| Route | Page | Key components |
|---|---|---|
| `/login`, `/register` | Mentor auth (distinct branding) | |
| `/apply` | Mentor application wizard | MultiStepForm, FileUpload, StatusTracker |
| `/` | Mentor dashboard | TodaySchedule, PendingMenteeRequests, MenteeProgressTiles, ImpactStats, VerificationQueueCount |
| `/mentees` | Mentees list | MenteeCard, ProgressBar |
| `/mentees/:id` | Mentorship workspace | Goals, Milestones, CheckInsTimeline, ActionItems, SharedNotes, ChatPanel |
| `/office-hours` | Slot manager | WeeklyGrid, RecurringRuleForm, CapacityConfig |
| `/verifications` | Skill verification queue | ProofViewer, DecisionForm |
| `/learn` | Learn tab (peer exchange as learner) | Reuses student components via shared package |
| `/schedule`, `/sessions/:id`, `/chat` | Same patterns as student, mentor-themed | |
| `/impact` | Impact report | Charts and summary numbers |
| `/profile`, `/settings` | Mentor profile & settings | |

## 16.5 Admin Portal – pages and routes

`/login` (+2FA), `/` (KPI dashboard), `/users`, `/users/:id`, `/mentor-applications`, `/reports` (moderation queue), `/taxonomy`, `/credits` (policy, adjustments, disputes), `/announcements`, `/analytics` (time series, top skills, department heatmap, mentor load), `/audit-logs`, `/settings`.

## 16.6 Frontend engineering rules

- TypeScript strict mode; ESLint + Prettier; absolute imports (`@/`).
- Server state with TanStack Query (keys per resource, optimistic updates for requests/bookmarks); UI state with Zustand/local state.
- Forms with React Hook Form + Zod schemas that mirror backend validation.
- A single Axios instance per app: attaches `Authorization`, retries once after a `401` via `/api/auth/refresh`, maps error envelope to typed `ApiError`.
- Route guards: `RequireAuth(portal)`; if the token audience mismatches, redirect to the correct portal's login with a message.
- Every list has loading skeleton, empty state, and error state components.
- Accessibility: semantic HTML, labelled inputs, focus management in dialogs, colour-contrast tokens.
- No secrets in frontend env; only `VITE_API_BASE_URL`, `VITE_WS_URL`, `VITE_JITSI_DOMAIN`.

---

# 17. Repository Structure, Configuration and DevOps

## 17.1 Monorepo layout

```
educhain/
├── README.md
├── AGENTS.md                      # agent operating rules (section 0.2)
├── docs/
│   ├── EDUCHAIN_MASTER_SPEC.md    # this document
│   ├── DECISIONS.md               # ADRs
│   ├── api/                       # exported OpenAPI JSON per service
│   └── plans/                     # per-phase plans written by the agent
├── backend/
│   ├── pom.xml                    # parent POM (dependencyManagement, plugins, Java 21)
│   ├── common/
│   │   ├── common-core/
│   │   ├── common-security/
│   │   ├── common-events/
│   │   └── common-test/
│   ├── platform/
│   │   ├── discovery-server/
│   │   └── api-gateway/
│   └── services/
│       ├── auth-service/
│       ├── user-service/
│       ├── skill-service/
│       ├── exchange-service/
│       ├── session-service/
│       ├── credit-service/
│       ├── mentorship-service/
│       ├── communication-service/
│       └── admin-service/
├── frontend/                      # see section 16.1
├── infra/
│   ├── docker/
│   │   ├── docker-compose.yml           # infra only (mysql, redis, mongo, rabbit, minio, mailhog)
│   │   ├── docker-compose.services.yml  # all backend services
│   │   └── docker-compose.frontend.yml
│   ├── mysql/init/                # creates one schema + user per service
│   └── monitoring/                # prometheus.yml, grafana dashboards (optional)
├── scripts/                       # build-all.sh, seed-data.sh, run-local.sh
├── .env.example
└── .github/workflows/             # ci-backend.yml, ci-frontend.yml
```

## 17.2 Service internal structure (template)

```
auth-service/
  pom.xml
  Dockerfile
  src/main/java/com/educhain/auth/
    AuthServiceApplication.java
    config/        (SecurityConfig, JwtConfig, RabbitConfig, OpenApiConfig)
    controller/
    dto/           (request/response records)
    entity/
    repository/
    service/
    mapper/        (MapStruct)
    event/         (publishers, listeners, outbox)
    exception/     (domain exceptions + GlobalExceptionHandler)
    client/        (Feign clients)
  src/main/resources/
    application.yml
    db/migration/  (Flyway)
  src/test/java/... (unit + integration with Testcontainers)
```

## 17.3 Environment variables (`.env.example`)

```
# --- Database ---
MYSQL_ROOT_PASSWORD=change_me
MYSQL_HOST=mysql
MYSQL_PORT=3306
# per-service credentials created by infra/mysql/init
AUTH_DB_USER=auth_user
AUTH_DB_PASSWORD=change_me
# (repeat for: USER_, SKILL_, EXCHANGE_, SESSION_, CREDIT_, MENTORSHIP_, COMM_, ADMIN_)

# --- Messaging / cache / storage ---
RABBITMQ_HOST=rabbitmq
RABBITMQ_USER=educhain
RABBITMQ_PASSWORD=change_me
REDIS_HOST=redis
MONGO_URI=mongodb://mongo:27017
MINIO_ENDPOINT=http://minio:9000
MINIO_ACCESS_KEY=change_me
MINIO_SECRET_KEY=change_me

# --- Security ---
JWT_PRIVATE_KEY_PATH=/run/secrets/jwt_private.pem
JWT_PUBLIC_KEY_PATH=/run/secrets/jwt_public.pem
JWT_ACCESS_TTL_MINUTES=15
JWT_REFRESH_TTL_DAYS=7
INTERNAL_SERVICE_SECRET=change_me
ALLOWED_EMAIL_DOMAINS=college.edu.in

# --- Mail ---
SMTP_HOST=mailhog
SMTP_PORT=1025
MAIL_FROM=no-reply@educhain.local

# --- Video ---
JITSI_DOMAIN=meet.jit.si
JITSI_JWT_ENABLED=false
JITSI_APP_ID=
JITSI_APP_SECRET=

# --- Frontend origins ---
STUDENT_ORIGIN=http://localhost:5173
MENTOR_ORIGIN=http://localhost:5174
ADMIN_ORIGIN=http://localhost:5175
```

## 17.4 Docker Compose (infra) – reference

```yaml
services:
  mysql:
    image: mysql:8
    environment: { MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD} }
    ports: ["3306:3306"]
    volumes: [mysql_data:/var/lib/mysql, ./mysql/init:/docker-entrypoint-initdb.d]
    healthcheck: { test: ["CMD", "mysqladmin", "ping", "-h", "localhost"], interval: 10s, retries: 10 }
  redis:
    image: redis:7
    ports: ["6379:6379"]
  mongo:
    image: mongo:7
    ports: ["27017:27017"]
    volumes: [mongo_data:/data/db]
  rabbitmq:
    image: rabbitmq:3-management
    environment: { RABBITMQ_DEFAULT_USER: ${RABBITMQ_USER}, RABBITMQ_DEFAULT_PASS: ${RABBITMQ_PASSWORD} }
    ports: ["5672:5672", "15672:15672"]
  minio:
    image: minio/minio
    command: server /data --console-address ":9001"
    environment: { MINIO_ROOT_USER: ${MINIO_ACCESS_KEY}, MINIO_ROOT_PASSWORD: ${MINIO_SECRET_KEY} }
    ports: ["9000:9000", "9001:9001"]
    volumes: [minio_data:/data]
  mailhog:
    image: mailhog/mailhog
    ports: ["1025:1025", "8025:8025"]
volumes: { mysql_data: {}, mongo_data: {}, minio_data: {} }
```

Each backend service Dockerfile: multi-stage (Maven build → `eclipse-temurin:21-jre` runtime), non-root user, `HEALTHCHECK` against `/actuator/health`.

## 17.5 Standard `application.yml` skeleton (per service)

```yaml
server:
  port: ${SERVER_PORT:8083}
spring:
  application:
    name: skill-service
  datasource:
    url: jdbc:mysql://${MYSQL_HOST:localhost}:${MYSQL_PORT:3306}/educhain_skill?useSSL=false&serverTimezone=UTC
    username: ${SKILL_DB_USER}
    password: ${SKILL_DB_PASSWORD}
  jpa:
    hibernate.ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
  rabbitmq:
    host: ${RABBITMQ_HOST:localhost}
    username: ${RABBITMQ_USER}
    password: ${RABBITMQ_PASSWORD}
eureka:
  client:
    service-url:
      defaultZone: http://${EUREKA_HOST:localhost}:8761/eureka
management:
  endpoints.web.exposure.include: health,info,prometheus
  tracing.sampling.probability: 1.0
```

## 17.6 CI/CD

**Backend workflow** (on PR and `main`): checkout → JDK 21 → `mvn -B verify` (unit + Testcontainers) → OWASP dependency-check → build Docker images → push to registry on `main`.
**Frontend workflow:** pnpm install → lint → type-check → vitest → build all three apps → Playwright smoke tests against compose stack (nightly).
**Branching:** trunk-based with short-lived feature branches; Conventional Commits (`feat(FR-EX-02): ...`); PR template with checklist (tests, docs, migration, security).

## 17.7 Observability

- **Logs:** JSON logs with `correlationId`, `userId`, `service`; shipped to Loki/ELK.
- **Metrics:** Micrometer → Prometheus; Grafana dashboards: JVM, HTTP latency per route, DB pool, RabbitMQ queue depth, business KPIs (sessions started, credits settled).
- **Tracing:** OpenTelemetry/Zipkin; gateway creates `traceId`, propagated through Feign and RabbitMQ headers.
- **Alerts:** error rate > 2 %, p95 latency > 1 s, DLQ depth > 0, ledger reconciliation mismatch, failed-login spike.

## 17.8 Deployment phases

| Stage | Where | How |
|---|---|---|
| Local dev | Laptop | Docker Compose infra + run services from IDE/`mvn spring-boot:run` |
| Demo / college server | Single VM | Full Docker Compose with reverse proxy (Nginx/Caddy) + Let's Encrypt |
| Scale-out | Kubernetes (managed or k3s) | Helm charts, HPA on CPU/RPS, managed MySQL, managed Redis |

---

# 18. Migration Plan from the Prototype

Because a working prototype exists (auth, skills, requests, scheduler, dashboard, video), do **not** discard its learning.

1. **Freeze** the prototype branch as `legacy-prototype`; tag it.
2. **Inventory** its endpoints, tables, and React components. The agent should produce `docs/LEGACY_INVENTORY.md` mapping each item to a new service/page.
3. **Rebuild, don't port** the backend: write each service fresh according to this spec, reusing good business logic (validation rules, UI components) where they fit.
4. **Data migration** (only if real data exists): write one-off SQL scripts mapping old `users` → `auth.users` + `user.profiles`, old skills → `skill_offers`, old requests → `exchange_requests` (map old statuses to the new state machine). Passwords: if the old hash is BCrypt, keep it; otherwise force password reset.
5. **Frontend reuse:** copy reusable presentational components (cards, forms) into `packages/ui`; rewrite data-fetching with the shared API client.
6. **Cut-over** only when R1 acceptance tests pass.

---

# 19. Testing and Quality Strategy

## 19.1 Test pyramid

| Level | Tooling | Scope | Target |
|---|---|---|---|
| Unit | JUnit 5, Mockito | Service logic, mappers, state machines, credit math | ≥ 70 % line coverage on `service` packages; 100 % on credit calculations |
| Slice | `@DataJpaTest`, `@WebMvcTest` | Repositories, controllers, validation | All endpoints |
| Integration | Testcontainers (MySQL, RabbitMQ, Redis, Mongo) | Flyway migrations, outbox → broker → consumer, security rules | Each service |
| Contract | Spring Cloud Contract or Pact | Feign clients vs provider APIs | Cross-service calls |
| End-to-end | Playwright | Full journeys through the portals | 10 critical journeys |
| Performance | k6 or Gatling | Search, request creation, chat | Before R2 release |
| Security | OWASP ZAP baseline, dependency scan | Gateway and auth | CI nightly |

## 19.2 Critical E2E journeys

1. Student registers, verifies OTP, logs in, completes profile.
2. Student posts a skill; another student finds it via search and sends a request.
3. Teacher accepts, picks slot; both receive notifications; session appears in calendars.
4. Both join the Jitsi session, confirm completion; credits settle; both review.
5. Late cancellation penalty is applied correctly.
6. Teacher no-show leads to refund and reliability penalty.
7. Mentor applies; admin approves; mentor logs into mentor portal; sets office hours.
8. Student books an office hour; mentor adds action items; student completes them.
9. Student requests skill verification; mentor verifies; verified badge appears on the skill card.
10. Admin handles a report: content hidden, user warned, audit log entry created.

## 19.3 Definition of Done (applies to every task)

- Code compiles; `mvn verify` / `pnpm test` pass.
- New endpoints documented in OpenAPI and added to `docs/api/`.
- Authorization tested (positive and negative).
- Flyway migration included and runs on an empty DB.
- No secrets, no TODOs without an issue reference.
- README of the service updated with endpoints, events, and environment variables.
- Logging and metrics added for new business operations.

---

# 20. Step-by-Step Implementation Plan for Antigravity

**How the agent should work:** take one phase, write a short plan (`docs/plans/phase-XX.md`), implement tasks in order, run the verification commands, update docs, commit, then stop and report. The human reviews before the next phase. **Only the 11 components in Chapter 10 are built. Chapter 23 items are out of scope.**

**Prompt template for each phase (copy and fill):**

> Read `docs/EDUCHAIN_MASTER_SPEC.md` and `AGENTS.md`. Implement **Phase {N}: {name}** exactly as described in Chapter 20, using the data model in Chapter 11 and the APIs in Chapter 12 for the services involved. Do not implement anything listed in Chapter 23. First write a plan to `docs/plans/phase-{N}.md`. Then implement task by task. After each task run the build and tests. At the end, run the Definition of Done checklist (section 19.3), list what is finished and what is deferred, and stop.

## Phase 0 – Foundation and Platform Services

**Goal:** a running skeleton where services register with Eureka and are reachable through the gateway.

| # | Task | Details |
|---|---|---|
| 0.1 | Create monorepo | Structure from 17.1; `README.md`, `.gitignore`, `.editorconfig`, `.env.example` |
| 0.2 | Parent POM | Java 21; Spring Boot + Spring Cloud BOMs; compiler `-parameters`, surefire/failsafe, jacoco, spotless/checkstyle; dependency management for Lombok, MapStruct, springdoc, Testcontainers |
| 0.3 | `common-core` | `ApiResponse<T>`, `ApiError`, `ErrorCode`, `BusinessException` hierarchy, base `GlobalExceptionHandler`, `PageMeta`, correlation-ID filter, `TenantContext` |
| 0.4 | `common-security` | `JwtAuthFilter` (JWKS), `CurrentUser` resolver, `@RequirePortal`, internal-token filter |
| 0.5 | `common-events` | `EventEnvelope`, payload records (10.13), outbox entity + relay helper |
| 0.6 | `discovery-server` | Eureka on 8761 |
| 0.7 | `api-gateway` | Routes from 10.2, CORS, correlation ID, Redis rate limiter, JWT filter (permit-all until auth exists), global error handler |
| 0.8 | Infra compose | 17.4 plus MySQL init script creating the 8 schemas and users |
| 0.9 | CI | GitHub Actions backend workflow (build only) |

**Verify:** infra compose up → start discovery-server and api-gateway → Eureka lists the gateway; `GET http://localhost:8080/actuator/health` is `UP`.

## Phase 1 – auth-service (student, mentor and admin login)

| # | Task | Details |
|---|---|---|
| 1.1 | Project + Flyway V1 | Tables 11.1; seed roles; seed one SUPER_ADMIN from env on first start |
| 1.2 | Registration | `/student/register`, `/mentor/register`; domain whitelist; BCrypt; hashed OTP; email via Mailhog with Thymeleaf template |
| 1.3 | OTP | `/verify-otp`, `/resend-otp` with attempt limits and cool-down (Redis counters) |
| 1.4 | Login per portal | `/student/login`, `/mentor/login`, `/admin/login` + `/admin/login/2fa`; mismatch → `WRONG_PORTAL`; lockout; `login_attempts` |
| 1.5 | JWT | RS256 keys from files; `aud` claim; JWKS endpoint |
| 1.6 | Refresh tokens | Hashed storage, rotation, reuse detection, cookie handling; `/refresh`, `/logout`, `/logout-all` |
| 1.7 | Password flows | forgot / reset / change |
| 1.8 | TOTP | setup/confirm; mandatory for admin role |
| 1.9 | Events | Outbox + `user.registered`, `user.verified`, `user.suspended` |
| 1.10 | Gateway integration | Turn on the JWT filter using JWKS; portal-audience rules per route group |
| 1.11 | Tests | Token service, lockout, wrong portal, expired token, refresh reuse |

**Verify:** register → OTP in Mailhog → verify → login returns a token with `aud=student`; the same account on `/mentor/login` returns 403 `WRONG_PORTAL`.

## Phase 2 – user-service (profiles + files)

| # | Task | Details |
|---|---|---|
| 2.1 | Skeleton + Flyway | Tables 11.2; seed departments |
| 2.2 | Event consumer | `user.verified` → blank profile (idempotent) |
| 2.3 | Profile APIs | `GET/PUT /users/me`, `GET /users/{id}` with privacy filtering; completeness calculator |
| 2.4 | Availability APIs | weekly slots + exceptions; no overlaps; 15-minute granularity |
| 2.5 | Privacy, preferences, block/unblock | |
| 2.6 | File module | MinIO client; upload with MIME/size validation, checksum, pre-signed URL; auto-create buckets (table `file_objects`, 11.13) |
| 2.7 | Avatar flow | upload → set `avatar_file_id` |
| 2.8 | Tests | Privacy rules, availability validation, file validation |

## Phase 3 – skill-service

| # | Task | Details |
|---|---|---|
| 3.1 | Skeleton + Flyway | 11.3; seed categories and ~150 skills (Appendix A) |
| 3.2 | Offer CRUD | validation, max 10 active, owner checks, rate-band constants (policy comes in Phase 9) |
| 3.3 | Learning needs CRUD | |
| 3.4 | Search | `SkillSearchPort` + FULLTEXT implementation; filters/sorts from 12.6; pagination; teacher summary from user-service (Caffeine cache) |
| 3.5 | Bookmarks, trending, suggested teachers | 15.1 |
| 3.6 | Proofs and verification-request endpoints | decision endpoint protected by `MEN` portal (used fully in Phase 12) |
| 3.7 | Events | `skill.offer_created/updated`, `skill.need_created` |
| 3.8 | Tests | Search, limits, authorization |

## Phase 4 – exchange-service (requests + scheduling)

| # | Task | Details |
|---|---|---|
| 4.1 | Skeleton, Flyway, entities | 11.4 and 11.5 in one schema `educhain_exchange` |
| 4.2 | Create request | offer active, not own offer, no block, daily cap, no duplicate pending; credit estimate through a `CreditEstimator` interface (constant until Phase 9) |
| 4.3 | State machine | explicit `ExchangeStateMachine` with the transition table in 7.2; history rows; optimistic locking |
| 4.4 | Accept / decline / counter / cancel | guards + events |
| 4.5 | Expiry job | `ExpireRequestsJob` + ShedLock |
| 4.6 | Scheduling module | free-slot computation (availability from user-service minus bookings); proposals; bookings; conflict checks; reschedule (max 2); cancel rule (2 h) |
| 4.7 | ICS | RFC 5545 file generation |
| 4.8 | Reminders | `reminder_jobs` → `schedule.reminder_due` (24 h, 1 h, 10 min) |
| 4.9 | Event wiring | slot confirmed → request `SCHEDULED` → publish `schedule.slot_confirmed` |
| 4.10 | Tests | table-driven state-machine tests (every valid and invalid transition), conflict detection, expiry |

## Phase 5 – session-service (video + reviews)

| # | Task | Details |
|---|---|---|
| 5.1 | Skeleton + Flyway | 11.6 and 11.8 in schema `educhain_session` |
| 5.2 | Session creation | on `schedule.slot_confirmed` |
| 5.3 | `VideoProvider` + `JitsiVideoProvider` | HS256 JWT when enabled |
| 5.4 | Join-token API | time-window and participant checks |
| 5.5 | Heartbeat / leave / confirm / dispute | effective-minutes calculation |
| 5.6 | Jobs | `NoShowDetectionJob`, `AutoCompleteJob` |
| 5.7 | Review module | APIs in 12.11, 24 h edit window, reputation formula, `reputation.updated` (skill-service updates `avg_rating`) |
| 5.8 | Events | `session.started`, `session.completed`, `session.no_show`, `review.submitted` |
| 5.9 | Tests | overlap-minutes, no-show rules, token validation, review rules |

## Phase 6 – Frontend foundation and Student Portal (R1)

| # | Task | Details |
|---|---|---|
| 6.1 | pnpm workspace, shared packages | `ui`, `api-client`, `auth-lib`, `utils` (16.1) |
| 6.2 | Design system | Tailwind tokens; Button, Input, Select, Modal, Toast, Card, Table, Tabs, Avatar, Badge, Skeleton, EmptyState, Pagination |
| 6.3 | `auth-lib` | in-memory token store, silent refresh, Axios interceptors, `RequireAuth` with portal check |
| 6.4 | Student auth pages | login, register, OTP, forgot/reset |
| 6.5 | Layout + dashboard | navbar, notification-bell placeholder, widgets using real APIs |
| 6.6 | Explore + skill detail | search, filters, request modal |
| 6.7 | My skills, requests, schedule, session room | Jitsi IFrame with join token; review prompt after session |
| 6.8 | Profile / settings | availability editor |
| 6.9 | Typed API client from OpenAPI | `pnpm gen:api` |
| 6.10 | Tests | component tests + Playwright journeys 1–4 |

## Phase 7 – Mentor Portal shell and mentor onboarding

| # | Task | Details |
|---|---|---|
| 7.1 | `apps/mentor-portal` | own theme, logo, login/register; requires `aud=mentor` |
| 7.2 | Gated area | until approved, only `/apply` and `/status` are reachable |
| 7.3 | Minimal `mentorship-service` | `mentor_applications` + submit/status APIs |
| 7.4 | Minimal `admin-service` | list applications + approve/reject → `mentor.application_approved` (auth-service adds MENTOR role) |
| 7.5 | Tests | journey 7 (partial) |

## Phase 8 – R1 stabilization (tag `v0.1`)

- Fix cross-service defects; add contract tests for Feign clients.
- Run a k6 load script for search and request creation (`scripts/perf/`).
- Security pass using the OWASP checklist (13.4).
- Write `docs/R1_RELEASE_NOTES.md`.

## Phase 9 – credit-service (wallet + leaderboard)

| # | Task | Details |
|---|---|---|
| 9.1 | Skeleton + Flyway | 11.7 |
| 9.2 | Wallet + ledger core | idempotency keys; optimistic locking; tests for every ledger operation (balance can never go negative) |
| 9.3 | Welcome bonus | consume `user.verified` |
| 9.4 | Escrow | `exchange.accepted` → hold; `exchange.cancelled` → release; internal REST for balance pre-check |
| 9.5 | Settlement | `session.completed`; algorithm 14.4; caps; multipliers; pair-limit |
| 9.6 | Penalties | no-show and late-cancel |
| 9.7 | Policy versioning | `credit_policies`; admin APIs (`ADM`) |
| 9.8 | Reconciliation job | nightly ledger vs wallet check; alert metric |
| 9.9 | Replace placeholders | `CreditEstimator` calls credit-service; skill-service reads rate band |
| 9.10 | Leaderboard module | Redis sorted sets, rebuild from ledger, `/api/credits/leaderboard` |
| 9.11 | Student UI | wallet page, ledger table, estimate in request modal, leaderboard page |
| 9.12 | Tests | random sequences of operations keep the invariant (sum of ledger = balances) |

## Phase 10 – communication-service (chat + notifications)

| # | Task | Details |
|---|---|---|
| 10.1 | Skeleton | MongoDB + Redis + Spring Mail |
| 10.2 | Notification module | consume events in 15.4; Thymeleaf templates; MongoDB feed; WebSocket push; preferences + quiet hours; DLQ handling |
| 10.3 | Chat module | STOMP, history API, presence, block checks, attachments (file ids), rate limit |
| 10.4 | Gateway | WebSocket route `/ws/**` |
| 10.5 | Student + mentor UI | notification centre and bell, chat page |
| 10.6 | Tests | event-to-notification mapping, WebSocket integration test |

## Phase 11 – admin-service and Admin Portal (tag `v0.2`)

| # | Task | Details |
|---|---|---|
| 11.1 | Complete `admin-service` | users, reports, moderation actions, taxonomy admin, announcements, audit logs |
| 11.2 | Analytics module | event consumer → `event_fact`; nightly `daily_metrics`; APIs in 12.13 |
| 11.3 | Report / block UX | report dialog in student and mentor portals |
| 11.4 | `apps/admin-portal` | login + 2FA, KPI dashboard, users, reports queue, taxonomy, credit policy, announcements, analytics charts (Recharts), audit logs |
| 11.5 | Tests | audit-log row on every admin mutation (parameterised test); journey 10 |

## Phase 12 – mentorship-service complete and Mentor Portal (tag `v0.3`)

| # | Task | Details |
|---|---|---|
| 12.1 | Complete `mentorship-service` | tables 11.9: profile, office hours, mentorship requests, goals, milestones, check-ins, action items, notes |
| 12.2 | Office-hour booking | `mentorship.office_hour_booked` → exchange-service booking → session-service session; no credit escrow; mentor points awarded |
| 12.3 | Mentor Portal pages | dashboard, mentees, mentee workspace, office hours, verification queue, impact, Learn tab (16.4) |
| 12.4 | Student Portal additions | mentor directory, request mentor, my mentorships (goals, action items) |
| 12.5 | Skill verification end-to-end | student request → mentor review → `skill.verified` → badge on skill cards; 12-month expiry job |
| 12.6 | Admin additions | mentor-application queue UX, mentor load analytics |
| 12.7 | Tests | journeys 7, 8, 9; max-mentee and capacity rules |

## Phase 13 – Hardening and release (tag `v1.0`)

- Full security review (13.4), dependency scan, rate-limit and lockout tests.
- Performance tuning: DB indexes from slow-query logs, caching, connection pools.
- Docker Compose for the full stack + reverse proxy and TLS for a college server.
- Backup/restore runbook; privacy policy and terms pages; accessibility pass.
- Documentation: `docs/RUNBOOK.md`, `docs/ONBOARDING.md`, final OpenAPI exports.

---

# 21. Sprint Plan Suggestion (4-member team)

| Sprint (2 weeks) | Focus | Owner suggestion |
|---|---|---|
| 1 | Phase 0 + 1 | Backend lead + DevOps |
| 2 | Phase 2 + 3 | Backend |
| 3 | Phase 4 + 5 | Backend |
| 3–4 | Phase 6 (parallel) | Frontend pair |
| 4 | Phase 7 + 8 | All |
| 5 | Phase 9 | Backend lead (critical) |
| 6 | Phase 10 | Backend + Frontend |
| 7 | Phase 11 | Frontend (admin) + Backend |
| 8–9 | Phase 12 | All |
| 10 | Phase 13 | All |

With an AI agent writing most of the boilerplate, human effort goes to **review, testing and product decisions**.

---

# 22. Risks and Mitigations

| # | Risk | Impact | Likelihood | Mitigation |
|---|---|---|---|---|
| 1 | Scope creep: 11 components is still sizeable for a 4-person team | Delays | Medium | Build phase by phase; anything in Chapter 23 stays out of v1.0; merged services keep clean internal modules (`scheduling`, `review`, `leaderboard`, `chat`, `notification`, `analytics`) so they can be split out later |
| 2 | Credit inflation or farming | Platform loses trust | Medium | Caps, pair-limits, decay, abuse alerts, admin freeze (14.5) |
| 3 | Low early adoption ("empty marketplace") | No usage | High | Seed with mentors and club leads; run launch events with clubs; welcome bonus; leaderboard challenges; onboarding wizard recommends first skill |
| 4 | Distributed-system complexity (consistency, debugging) | Bugs | Medium | Outbox + idempotent consumers; correlation IDs; contract tests; ledger reconciliation |
| 5 | Video provider limits/reliability (public Jitsi) | Poor sessions | Medium | Self-host Jitsi for production; adapter pattern for Agora |
| 6 | Harassment / unsafe interactions | Reputation harm | Medium | Report/block, moderation SLA, verified identity, optional "on-campus public place" mode |
| 7 | Mentor quality varies | Poor guidance | Medium | Application review, ratings, admin removal, mentor onboarding guide |
| 8 | Privacy compliance gaps | Legal | Low–Medium | Consent, data export/delete, minimal data, retention jobs |
| 9 | AI agent produces inconsistent code across services | Rework | Medium | `AGENTS.md`, shared libs, templates, phase-by-phase review, CI checks (Checkstyle/Spotless, ArchUnit tests for layering) |
| 10 | Dependency/version conflicts (Boot/Cloud) | Build breaks | Medium | BOM-managed versions, ADRs, Dependabot |

**Pragmatic tip:** if time is very short, deliver Phases 0–6 first (auth, user, skill, exchange, session + student portal) with direct REST calls only, and introduce RabbitMQ at Phase 9 when credit-service needs it.

---

# 23. Future Scope (Deliberately Not in v1.0)

The items below were **removed from the first release** to keep the system small. The v1.0 design leaves room for them (tenant column, event bus, internal modules), so none requires a rewrite. The agent must **not** implement these unless the team explicitly asks.

| Area | Future item | How v1.0 prepares for it |
|---|---|---|
| Platform | `config-server` (central configuration) | Each service already reads environment variables |
| Platform | Kubernetes/Helm, centralised logs and traces | Containers + health endpoints exist |
| Intelligence | **AI recommendation engine** (`recommendation-service`): rule-based scoring, then embeddings, then feedback learning | MVP has trending + simple suggestions; events already carry the needed data |
| Trust | **Blockchain-backed certificates** (`certificate-service`): PDF certificates with QR, verification page, hash anchoring on a chain | Ledger and session history are the data source |
| Engagement | Badges, streaks, mentor leaderboard (`gamification-service`) | Leaderboard exists in credit-service |
| Mentorship | Mentorship **programs** (multi-week cohorts), **workshops/group sessions**, resource library, mentor impact certificates, mentor community channel | 1:1 mentorship and office hours cover the core need |
| Community | Study groups / skill circles, Q&A doubt forum with credit bounty, learning goals and paths | |
| Scheduling | Recurring session series, shared notes/whiteboard in session | |
| Chat | Typing indicator, read receipts, presence UI | |
| Notifications | Web push | Email + in-app already exist |
| Client | PWA (installable, offline shell), native mobile apps | Responsive web first |
| Identity | SSO with college Google/Microsoft accounts | OTP + JWT now |
| Localisation | Marathi/Hindi UI | UI text kept in one place per app |
| Scale | Multi-university (tenant management, federation), inter-campus exchange | `tenant_id` column in tables |
| Admin | Report exports (CSV/PDF), system health page, tenant management | Basic analytics exist |
| Analytics | Separate `analytics-service` with its own warehouse tables | admin-service consumes events today |
| Career | Link verified skills to internships/placement cell | |
| Accessibility | Live captions, low-bandwidth audio-only sessions | |

---

# Appendix A – Seed Data

**Skill categories → example skills**

| Category | Skills |
|---|---|
| Programming | Java, Python, C/C++, JavaScript, TypeScript, Spring Boot, Data Structures & Algorithms, SQL, Git/GitHub, Competitive Programming |
| Web & App Dev | React, HTML/CSS, Node.js, Flutter, Android (Kotlin), REST API design |
| Data & AI | Data Analysis (Pandas), Machine Learning basics, Power BI, Excel advanced, Prompt engineering |
| Design | Figma, Canva, UI/UX basics, Video editing, Photography, Logo design |
| Core Engineering | Arduino, Embedded C, AutoCAD, MATLAB, Circuit design |
| Languages | English communication, German, Japanese, Marathi writing, Hindi |
| Career | Résumé review, Mock interviews (technical/HR), Group discussion, LinkedIn profile, Internship search |
| Soft skills | Public speaking, Presentation design, Time management, Leadership |
| Academics | Engineering Mathematics, Physics, Digital Electronics, DBMS, OS, Computer Networks |
| Creative & Lifestyle | Guitar, Singing, Chess, Fitness basics, Cooking |

**Departments (example):** Computer Engineering, Information Technology, Electronics & Telecommunication, Mechanical, Civil, Electrical, AI & Data Science, MBA, MCA.

**Badges (Future scope – not built in v1.0):** First Session, 5 Sessions, 10 Sessions, 25 Hours Taught, Five-Star Teacher, Punctual Pro (10 on-time), Weekly Streak, Verified Skill, Community Helper, Workshop Host, Top Mentor, Mentor Marathon (50 mentoring hours).

**Dev users (for local testing only; created by a seed script, never in production):**

| Email | Role | Portal |
|---|---|---|
| `student1@college.edu.in` … `student20@…` | STUDENT | student |
| `mentor1@college.edu.in` … `mentor5@…` | MENTOR (approved) | mentor |
| `faculty1@college.edu.in` | FACULTY_MENTOR | mentor |
| `admin@college.edu.in` | SUPER_ADMIN | admin |

Sample data: 60 skill offers, 25 learning needs, 40 historical sessions with ratings and a few no-shows (so dashboards and leaderboards look real during demos).

---

# Appendix B – UX Notes for Key Screens

**Student dashboard.** Top row: three cards — *Next session* (countdown + Join button enabled 10 minutes before), *Credits* (balance, earned this month, small sparkline), *Pending requests* (count with quick Accept/Decline). Middle: "Recommended for you" carousel (R4; before that "Trending on campus"). Bottom: activity feed and weekly streak.

**Skill card.** Title, teacher avatar + name + year/department, level chip, verified badge (if any), rating stars and count, credits/hour, next available slot chip ("Today 6 PM"), **Request** button, bookmark icon.

**Request modal.** Pre-filled skill; message field (suggested starter templates); duration selector (30/45/60/90); price preview from `/credits/estimate`; optional "Offer a swap" dropdown listing my active offers; validation errors inline.

**Session room.** Large video area; right-side tabs: Chat, Notes, Resources; top bar with timer, "Leave", and "Report problem". After leaving: confirmation dialog ("Did this session take place as planned?") → feedback form (stars, tags, comment).

**Mentor dashboard.** Left sidebar navigation; top KPIs (active mentees, hours this month, avg rating, pending verifications). Main: today's timeline (office hours and sessions), pending mentee requests with brief, mentee progress tiles with traffic-light status (on track / at risk based on missed check-ins and overdue action items).

**Mentee workspace (mentor view).** Header with mentee profile and goal; tabs — Overview, Goals & Milestones, Check-ins, Action items, Notes (private/shared toggle), Chat, Sessions history. Primary action: "Schedule session".

**Admin dashboard.** KPI cards (users, active this week, sessions this week, completion rate, no-show rate, credits in circulation), time-series chart with metric selector, top-skills bar chart, department engagement heatmap, "Needs attention" list (open reports, mentor applications, abuse alerts, DLQ messages).

**Empty states:** every list page needs a friendly explanation and a call-to-action (e.g., "No sessions yet — explore skills").

**Mobile-first:** all portals are responsive; student portal prioritises a bottom navigation bar on small screens.

---

# Appendix C – Ready-to-Use Prompts for Antigravity

1. **Bootstrap:** "Read the master spec. Execute Phase 0 completely. Create the folder structure in 17.1, the parent POM, the common libraries and the two platform services (discovery-server and api-gateway). Do not create business services yet. Provide the commands I should run to start everything."
2. **Service generation (generic):** "Create `{service}-service` following the template in 17.2. Implement the entities from section 11.x as Flyway migrations and JPA entities, the endpoints from 12.x with DTO validation and OpenAPI annotations, the events listed in 10.x, and tests. Use `common-*` libraries. Do not modify other services except adding gateway routes and compose entries."
3. **Frontend page:** "Implement the `{route}` page in `apps/{portal}` as specified in 16.x. Use `packages/ui` components, the typed API client, TanStack Query, loading/empty/error states, and write component tests."
4. **Review pass:** "Review the code changed in the last phase against the Agent Operating Rules and the Definition of Done. List violations and fix them."
5. **Security pass:** "Audit auth-service and the gateway against section 13. Write failing tests for any gap, then fix."
6. **Explain mode:** "Summarise what you implemented in this phase in a README section: architecture, endpoints, events, how to run, how to test."

---

# Appendix D – Traceability Checklist (copy into your tracker)

Tick when feature is implemented **and** tested.

**Common:** FR-AU-01..06 ☐ · FR-PR-01..05 ☐ · FR-NT-01,02,04 ☐ · FR-CH-01,02 ☐ · FR-RP-01..02 ☐ · FR-A11Y-01 ☐

**Student:** FR-SK-01..07 ☐ · FR-EX-01..04 ☐ · FR-SC-01..03 ☐ · FR-SE-01,02,03,05 ☐ · FR-CR-01..05 ☐ · FR-LB-01 ☐ · FR-DB-01 ☐ · FR-MN-01 ☐

**Mentor:** FR-MP-01..06, 08, 09, 15..17 ☐ (FR-MP-07, 10..14 are Future scope)

**Admin:** FR-AD-01..08, 10, 11 ☐ (FR-AD-09, 12, 13 are Future scope)

---

# Appendix E – Open Questions for the Team (decide before Phase 3)

1. Will mentor sessions be free for mentees, or should mentors optionally earn credits?
2. Is the **allowed email domain** a single domain or multiple (students vs faculty)?
3. Should mentors be allowed to be **alumni** who no longer have a university email? (Requires alternative verification.)
4. Do you want **session recording** (default off) for safety/quality?
5. Should credits **expire** (decay) or only be capped?
6. Self-host Jitsi for the demo or use the public instance?
7. Is a **Marathi/Hindi** UI required for the first release?
8. Who is the admin owner at the university (needed for the mentor approval process)?

Where a question is unanswered, the agent should use the default stated in this document and note the assumption in `docs/DECISIONS.md`.

---

# Appendix F – Glossary

| Term | Meaning |
|---|---|
| **Audience (`aud`)** | JWT claim stating which portal the token is valid for |
| **Escrow** | Credits temporarily locked when a session is booked, released when it completes |
| **Ledger** | Append-only record of every credit movement |
| **Outbox pattern** | Writing an event to a table in the same transaction as the data change, then publishing it asynchronously |
| **Saga** | A multi-service workflow made of local transactions with compensating actions |
| **Idempotency key** | A unique key that ensures an operation applied twice has the effect of once |
| **Mentor points** | Non-spendable reputation points awarded to mentors |
| **Office hours** | Pre-published mentor availability slots that students can book |
| **Tenant** | A university (organisation) using the platform |
| **DLQ** | Dead-letter queue for messages that repeatedly fail processing |
| **JWKS** | JSON Web Key Set – public keys used to verify JWTs |
| **ADR** | Architecture Decision Record |
| **PWA** | Progressive Web App |

---

# Appendix G – Sources Consulted for the Market Analysis

Public material reviewed in November 2026: Stanford CS194H "SkillSwap" final report (2017); Theseus thesis "Design and implementation of app frontend for a peer-to-peer knowledge exchange platform" (TutorSwap, 2026); WPI timebanking Major Qualifying Project report; Penn State research news on the WithShare exchange app; Devpost projects "Shellp" and "SkillSwap Peer-to-Peer Skill Exchange App"; the PeerLearn showcase on Peerlist; a published proposal for a college skill-exchange platform; ADPList and MentorCruise public guides and comparison pages; Software Advice / G2 listings for institutional mentoring software (Mentorloop, Chronus, PeopleGrove); and campus career-platform announcements (Handshake/12Twenty). Feature claims in Chapter 3 are summaries of these public descriptions; verify pricing and features directly with each vendor before citing them externally.

*— End of document —*
