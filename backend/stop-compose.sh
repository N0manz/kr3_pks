#!/usr/bin/env bash
# Остановка без удаления данных (volume не удаляется).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
docker compose --env-file "$ROOT/.env" -f "$ROOT/backend/docker-compose.yml" down
