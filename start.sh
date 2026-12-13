#!/usr/bin/env bash
# Starts the API (port 8080) and the review UI (port 5173) from the committed outputs. No key, no network
# beyond installing dependencies the first time. Ctrl+C stops both.
set -euo pipefail
cd "$(dirname "$0")"

(cd backend && ./mvnw -q -DskipTests package)
[ -d frontend/node_modules ] || (cd frontend && npm ci)

java -jar backend/target/case-intake.jar &
API_PID=$!
trap 'kill $API_PID 2>/dev/null' EXIT INT TERM

echo "Waiting for the API on http://localhost:8080 ..."
for _ in $(seq 1 60); do
  if curl -fs http://localhost:8080/api/catalog >/dev/null 2>&1; then break; fi
  sleep 1
done

echo "Open http://localhost:5173"
cd frontend && npm run dev
