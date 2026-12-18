# discovery-server

Netflix Eureka Service Registry for EduChain (port `8761`).

## Endpoints
- Eureka UI & API: `http://localhost:8761`
- Health: `GET /actuator/health`
- Metrics: `GET /actuator/prometheus`

## Environment Variables
- `SERVER_PORT` (default `8761`)
- `EUREKA_HOST` (default `localhost`)
