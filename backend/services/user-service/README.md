# user-service

Campus profiles, onboarding gate, availability calendar, privacy/blocks, achievements, public skill transcript, and MinIO object storage (port `8082`).

## Endpoints
- Departments: `GET /api/departments` (Public)
- Profiles & Onboarding: `GET /api/users/me`, `PUT /api/users/me`, `PUT /api/users/me/onboarding`, `POST /api/users/me/avatar`, `GET /api/users/{id}`
- Privacy & Blocks: `GET/PUT /api/users/me/privacy`, `GET/PUT /api/users/me/notification-preferences`, `GET /api/users/me/blocks`, `POST/DELETE /api/users/{id}/block`
- Availability: `GET/PUT /api/users/me/availability`, `POST/DELETE /api/users/me/availability/exceptions`
- Files (MinIO): `POST /api/files` (`avatars`, `skill-media`, `attachments`, `mentor-docs`), `GET /api/files/{id}/url`
- Achievements, Showcase & Transcript: `GET/POST /api/users/me/achievements`, `DELETE /api/users/me/achievements/{id}`, `GET /api/users/{id}/achievements`, `GET /api/users/{id}/showcase`, `GET /api/users/public/transcript/{slug}` (Public)
- Internal (`X-Internal-Token`): `GET /internal/users/{id}/summary`, `/availability`, `/blocked-check`

## Events (RabbitMQ `educhain.events`)
- Consumed: `user.verified`, `user.suspended`
- Published (Outbox): `profile.updated`, `availability.updated`

## Environment Variables
- `SERVER_PORT` (`8082`), `MYSQL_HOST`, `MYSQL_PORT`, `USER_DB_USER`, `USER_DB_PASSWORD`
- `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD`, `EUREKA_HOST`
- `JWKS_URI`, `MINIO_ENDPOINT`, `MINIO_PUBLIC_ENDPOINT`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY`, `INTERNAL_SERVICE_SECRET`
