# Запуск PostgreSQL и backend КР №3 (Windows PowerShell)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { throw "Нет $envFile: скопируйте .env.example в .env и заполните секреты" }
$compose = Join-Path $root 'backend/docker-compose.yml'
docker compose --env-file $envFile -f $compose up -d --wait
docker compose --env-file $envFile -f $compose ps
Write-Host 'Web: http://localhost:8080/   Swagger: http://localhost:8080/swagger-ui.html   Health: http://localhost:8080/actuator/health'
