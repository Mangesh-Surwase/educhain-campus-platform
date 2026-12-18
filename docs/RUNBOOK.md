# EduChain – Local Operations Runbook

## 1. Port & Database Schema Map

### Backend Services
| Service | Port | Database / Store | Health Endpoint |
|---|---|---|---|
| `discovery-server` | `8761` | — | `http://localhost:8761/actuator/health` |
| `api-gateway` | `8080` | Redis (`6379`) | `http://localhost:8080/actuator/health` |
| `auth-service` | `8081` | MySQL `educhain_auth`, Redis | `http://localhost:8081/actuator/health` |
| `user-service` | `8082` | MySQL `educhain_user`, MinIO | `http://localhost:8082/actuator/health` |
| `skill-service` | `8083` | MySQL `educhain_skill` | `http://localhost:8083/actuator/health` |
| `exchange-service` | `8084` | MySQL `educhain_exchange` | `http://localhost:8084/actuator/health` |
| `session-service` | `8085` | MySQL `educhain_session` | `http://localhost:8085/actuator/health` |
| `credit-service` | `8086` | MySQL `educhain_credit`, Redis | `http://localhost:8086/actuator/health` |
| `mentorship-service` | `8087` | MySQL `educhain_mentorship` | `http://localhost:8087/actuator/health` |
| `communication-service` | `8088` | MongoDB `educhain_comm`, MySQL `educhain_comm_cfg` | `http://localhost:8088/actuator/health` |
| `admin-service` | `8089` | MySQL `educhain_admin` | `http://localhost:8089/actuator/health` |

### Infrastructure & Portals
- **MySQL 8:** `localhost:3306` (schemas initialized by `infra/mysql/init/`)
- **Redis 7:** `localhost:6379`
- **MongoDB 7:** `localhost:27017` (`--wiredTigerCacheSizeGB 0.25`)
- **RabbitMQ:** `localhost:5672` (AMQP), `http://localhost:15672` (UI: `educhain` / `educhain_mq_dev`)
- **MinIO:** `http://localhost:9000` (S3 API), `http://localhost:9001` (Console: `educhain_minio` / `educhain_minio_secret`)
- **MailHog:** `localhost:1025` (SMTP), `http://localhost:8025` (Web Inbox)
- **Portals:** Student `http://localhost:5173`, Mentor `http://localhost:5174`, Admin `http://localhost:5175`

---

## 2. Running on 8 GB RAM / Core i3 Hardware

Every Spring Boot container in `infra/docker/docker-compose.services.yml` is capped at:
```text
JAVA_TOOL_OPTIONS="-Xms128m -Xmx256m"
```

### Staged Startup (Recommended on 8 GB RAM)
1. Start infrastructure first:
   ```powershell
   docker compose -f infra/docker/docker-compose.yml up -d
   ```
2. Start platform core:
   ```powershell
   docker compose -f infra/docker/docker-compose.yml -f infra/docker/docker-compose.services.yml up -d --no-deps discovery-server auth-service user-service api-gateway
   ```
3. Start only the domain services needed for your workflow (or remaining services in batches of 3):
   ```powershell
   docker compose -f infra/docker/docker-compose.yml -f infra/docker/docker-compose.services.yml up -d --no-deps skill-service exchange-service session-service
   docker compose -f infra/docker/docker-compose.yml -f infra/docker/docker-compose.services.yml up -d --no-deps credit-service communication-service mentorship-service admin-service
   ```
4. Inspect live memory usage:
   ```powershell
   docker stats --no-stream
   ```

---

## 3. Seeded Credentials & Testing Flows

- **Faculty Admin (`http://localhost:5175/login`):**
  - Email: `admin@college.edu.in` (from `SEED_ADMIN_EMAIL`)
  - Password: `ChangeMeAdmin123!` (from `SEED_ADMIN_PASSWORD`)
  - **First-Time 2FA Setup:** On first login, the screen displays a Base32 TOTP secret key (`setupRequired: true`). Add it to any TOTP authenticator (mobile app or desktop/browser Authenticator extension) and enter the 6-digit code.
- **Email OTP Verification:**
  - All registration and password-reset OTPs are delivered locally to MailHog at `http://localhost:8025`.

---

## 4. Common Troubleshooting

1. **Docker Desktop returns `500 Internal Server Error` on `//./pipe/dockerDesktopLinuxEngine`:**
   - Quit Docker Desktop, run `wsl --shutdown` in PowerShell, reopen Docker Desktop, and start containers in smaller batches.
2. **Gateway returns `503 Service Unavailable` right after startup:**
   - Wait 30–60s for the target service to pass `/actuator/health` and register with Eureka (`http://localhost:8761`).
3. **Gateway returns `401 Invalid access token` after `auth-service` restart:**
   - Ensure `api-gateway` can reach `http://auth-service:8081/api/auth/.well-known/jwks.json`; if `auth-service` restarted with a fresh ephemeral key, restart `api-gateway` or wait for JWKS cache expiry.
4. **Frontend Vitest memory issues on 8 GB RAM:**
   - Always run workspace tests sequentially: `pnpm --dir frontend --workspace-concurrency=1 -r test`.
