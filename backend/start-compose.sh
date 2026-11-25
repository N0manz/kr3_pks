#!/usr/bin/env bash
# Запуск PostgreSQL и backend КР №3 из любого каталога.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ENV_FILE="$ROOT/.env"
[ -f "$ENV_FILE" ] || { echo "Нет $ENV_FILE: скопируйте .env.example в .env и заполните секреты"; exit 1; }
docker compose --env-file "$ENV_FILE" -f "$ROOT/backend/docker-compose.yml" up -d --wait
docker compose --env-file "$ENV_FILE" -f "$ROOT/backend/docker-compose.yml" ps
echo "Web: http://localhost:8080/   Swagger: http://localhost:8080/swagger-ui.html   Health: http://localhost:8080/actuator/health"
