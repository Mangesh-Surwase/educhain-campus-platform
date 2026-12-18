# EduChain Skill Service (`skill-service`, Port `8083`)

Manages campus skill taxonomy, skill offerings, learning needs, urgent skill bounties, search (`SkillSearchPort`), rich media, likes/comments, and mentor verification.

## Database & Migrations
- Schema: `educhain_skill` (Flyway `V1__create_skill_tables.sql`, `V2__seed_taxonomy.sql`, and MySQL `V3__add_fulltext_index.sql`).

## Endpoints
- `GET /api/skills/categories` (Public/Auth) — 10 seeded categories + canonical campus skills
- `GET /api/skills/offers` (Auth) — Search & filter (`q`, `categoryId`, `skillId`, `level`, `mode`, `department`, `minRating`, `verifiedOnly`, `sort`, pagination)
- `GET /api/skills/offers/{id}` (Auth) — Detail view (teacher, MinIO media URLs, proofs, comments)
- `GET /api/skills/offers/me`, `POST`, `PUT /{id}`, `PATCH /{id}/status`, `DELETE /{id}` (Student/Mentor)
- `GET /api/skills/trending` (Auth) & `GET /api/skills/needs/{id}/suggestions` (Explainable scoring)
- `GET /api/skills/needs`, `GET /me`, `POST`, `PATCH /{id}/status`, `DELETE /{id}` (Needs & Urgent Bounties)
- `POST/DELETE /api/skills/offers/{id}/media`, `POST/DELETE /like`, `GET/POST/DELETE /comments`, `POST/DELETE /bookmark`, `GET /api/skills/bookmarks`, `POST/DELETE /proofs`
- `POST /api/skills/offers/{id}/verification-requests`, `GET /api/skills/verification-requests` (`MEN`), `POST /api/skills/verification-requests/{id}/decision` (`MEN`)
- `GET /internal/skills/offers/{id}`, `GET /internal/skills/users/{userId}/verified` (`X-Internal-Token`)

## Key Environment Variables
`MYSQL_HOST`, `MYSQL_PORT`, `SKILL_DB_USER`, `SKILL_DB_PASSWORD`, `USER_SERVICE_URL`, `JWKS_URI`, `INTERNAL_SERVICE_SECRET`, `RABBITMQ_HOST`, `EUREKA_HOST`.
