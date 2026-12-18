# Architecture Decision Records (ADRs)

## ADR-001: Java 21, Spring Boot & Spring Cloud Release Versions
- **Date:** 2026-12-02
- **Status:** Accepted
- **Context:** Section 9.3 specifies Java 21 LTS and latest stable Spring Boot 3.x + compatible Spring Cloud release train. Local JDK is Java 22, which supports `--release 21` bytecode generation cleanly.
- **Decision:** Target Java 21 (`maven.compiler.release=21`) with Spring Boot `3.4.5` and Spring Cloud `2024.0.1` (Moorgate), which are mutually compatible GA releases.
- **Consequences:** All modules share BOM-managed versions via `backend/pom.xml`.

## ADR-002: Nine MySQL Schemas Provisioned in Infra Init
- **Date:** 2026-12-02
- **Status:** Accepted
- **Context:** Phase 0 Task 0.8 mentions "8 schemas", while Section 10.0 lists 8 business MySQL schemas (`educhain_auth`, `educhain_user`, `educhain_skill`, `educhain_exchange`, `educhain_session`, `educhain_credit`, `educhain_mentorship`, `educhain_admin`) plus `educhain_comm_cfg` for `communication-service` (outbox/config).
- **Decision:** Provision all **9** MySQL schemas and dedicated DB users in `infra/mysql/init/01-init-schemas.sh`.
- **Consequences:** `communication-service` will have its MySQL config/outbox schema ready when Phase 10 starts without altering Docker volumes.

## ADR-003: Mandatory Feature Upgrades Incorporated into Existing 11 Services
- **Date:** 2026-12-02
- **Status:** Accepted
- **Context:** Legacy monolith (`reference/educhain-backend-main.zip`) inspection and user requirements introduced single-college PRN onboarding, skill post media/likes/comments, senior showcase profiles, 1-to-many broadcast webinars, Faculty Admin credit grants & rewards, in-meeting harassment reporting, and 4 complementary enhancements.
- **Decision:** Absorb all additions directly into the existing 11 microservices and 3 portals as documented in `docs/UPDATED_FEATURE_PLAN.md`, without adding extra services or Chapter 23 Future Scope technologies.
- **Consequences:** Preserves the 11-component deployment topology while delivering full campus safety and product completeness.

## ADR-004: Chainguard MinIO Image in Local Docker Compose
- **Date:** 2026-12-02
- **Status:** Accepted
- **Context:** `docker.io/minio/minio` returned `pull access denied` without authentication.
- **Decision:** Use `cgr.dev/chainguard/minio:latest` in `infra/docker/docker-compose.yml` for local S3-compatible object storage.
- **Consequences:** All MinIO APIs and console (`9000` / `9001`) pull and run out of the box without Docker Hub login.
