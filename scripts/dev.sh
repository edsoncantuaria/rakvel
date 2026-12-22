#!/usr/bin/env bash
# Rakvel — development stack: Postgres (docker) + backend 8187 + frontend 4287.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p /tmp/rakvel

docker compose up -d postgres
( cd backend && ./mvnw -q spring-boot:run > /tmp/rakvel/rakvel-backend.log 2>&1 & )
( cd frontend && npx ng serve > /tmp/rakvel/rakvel-frontend.log 2>&1 & )

echo "backend:  http://localhost:8187/api/v1/docs"
echo "frontend: http://localhost:4287"
echo "logs:     /tmp/rakvel/rakvel-backend.log · /tmp/rakvel/rakvel-frontend.log"
