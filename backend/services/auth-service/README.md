# auth-service

Identity, single-college PRN/domain verification, OTP activation, portal-scoped RS256 JWT issuance, refresh rotation, and TOTP 2FA service (port `8081`).

## Endpoints
- Registration & OTP: `POST /api/auth/student/register`, `/mentor/register`, `/verify-otp`, `/resend-otp`
- Portal Logins: `POST /api/auth/student/login`, `/mentor/login`, `/admin/login`, `/admin/login/2fa`
- Tokens & Sessions: `POST /api/auth/refresh`, `/logout`, `/logout-all`, `GET /api/auth/.well-known/jwks.json`
- Password & 2FA: `POST /api/auth/forgot-password`, `/reset-password`, `/change-password`, `/2fa/setup`, `/2fa/confirm`

## Events (RabbitMQ `educhain.events`)
- Published (Outbox): `user.registered`, `user.verified`, `user.suspended`
- Consumed: `admin.user_suspended`, `mentor.application_approved`

## Environment Variables
- `SERVER_PORT` (`8081`), `MYSQL_HOST`, `MYSQL_PORT`, `AUTH_DB_USER`, `AUTH_DB_PASSWORD`
- `REDIS_HOST`, `REDIS_PORT`, `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD`
- `SMTP_HOST`, `SMTP_PORT`, `MAIL_FROM`, `ALLOWED_EMAIL_DOMAINS`
- `JWT_PRIVATE_KEY_PATH`, `JWT_PUBLIC_KEY_PATH`, `JWT_ACCESS_TTL_MINUTES`, `JWT_REFRESH_TTL_DAYS`, `COOKIE_SECURE`
- `SEED_ADMIN_EMAIL`, `SEED_ADMIN_PASSWORD`, `INTERNAL_SERVICE_SECRET`
