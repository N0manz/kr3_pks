# Остановка без удаления данных (volume не удаляется)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
docker compose --env-file (Join-Path $root '.env') -f (Join-Path $root 'backend/docker-compose.yml') down
