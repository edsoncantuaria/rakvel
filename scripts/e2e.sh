#!/usr/bin/env bash
# Rakvel — full E2E against real PostgreSQL (docker) + backend + frontend dev.
# Usage: bash scripts/e2e.sh
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p /tmp/rakvel

BACKEND_PID=""
FRONTEND_PID=""
cleanup() {
  [ -n "$FRONTEND_PID" ] && kill "$FRONTEND_PID" 2>/dev/null || true
  [ -n "$BACKEND_PID" ] && kill "$BACKEND_PID" 2>/dev/null || true
}
trap cleanup EXIT

echo "── cleanup of previous runs"
fuser -k 8187/tcp 2>/dev/null || true
fuser -k 4287/tcp 2>/dev/null || true
sleep 2

echo "── postgres (docker compose, host 55487)"
docker compose up -d postgres
until docker exec rakvel-postgres pg_isready -U rakvel -d rakvel >/dev/null 2>&1 \
      || docker exec rakvel-postgres pg_isready -U rakvel -d postgres >/dev/null 2>&1; do sleep 1; done

echo "── reset database (clean first run)"
docker exec rakvel-postgres psql -U rakvel -d postgres -c \
  "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname='rakvel' AND pid <> pg_backend_pid();" >/dev/null
docker exec rakvel-postgres psql -U rakvel -d postgres -c "DROP DATABASE IF EXISTS rakvel;" >/dev/null
docker exec rakvel-postgres psql -U rakvel -d postgres -c "CREATE DATABASE rakvel;" >/dev/null

echo "── backend (port 8187)"
( cd backend && ./mvnw -q spring-boot:run > /tmp/rakvel/rakvel-backend.log 2>&1 & echo $! > /tmp/rakvel/rakvel-backend.pid )
BACKEND_PID=$(cat /tmp/rakvel/rakvel-backend.pid)
for i in $(seq 1 180); do
  if curl -sf http://localhost:8187/actuator/health >/dev/null 2>&1; then break; fi
  sleep 1
done
curl -sf http://localhost:8187/actuator/health >/dev/null || { echo "backend did not start"; tail -30 /tmp/rakvel/rakvel-backend.log; exit 1; }

echo "── frontend dev (port 4287)"
( cd frontend && npx ng serve > /tmp/rakvel/rakvel-frontend.log 2>&1 & echo $! > /tmp/rakvel/rakvel-frontend.pid )
FRONTEND_PID=$(cat /tmp/rakvel/rakvel-frontend.pid)
for i in $(seq 1 180); do
  if curl -sf http://localhost:4287 >/dev/null 2>&1; then break; fi
  sleep 1
done
curl -sf http://localhost:4287 >/dev/null || { echo "frontend did not start"; tail -30 /tmp/rakvel/rakvel-frontend.log; exit 1; }

echo "── playwright"
npx playwright test

echo "── captures"
node scripts/capturas.mjs

echo "E2E OK"
