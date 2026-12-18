#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
ENV_FILE="${ROOT_DIR}/.env"
if [ ! -f "${ENV_FILE}" ]; then
  cp "${ROOT_DIR}/.env.example" "${ENV_FILE}"
fi

docker compose -p educhain \
  -f "${ROOT_DIR}/infra/docker/docker-compose.yml" \
  -f "${ROOT_DIR}/infra/docker/docker-compose.services.yml" \
  --env-file "${ENV_FILE}" \
  up -d --build
