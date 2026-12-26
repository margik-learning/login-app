#!/usr/bin/env bash
# Starts the lab: Postgres (container lab-pg) and the lab copy of the login app (container lab-app).
# The first start also creates 2,000 users and 1,000,000 login events, which takes about half a minute.
#
#   ./start.sh                          1 CPU, 512 MB, like a small plan
#   CPUS=4 MEMORY=512m ./start.sh       other limits
#   LAB_NPLUSONE=false ./start.sh       any of the settings listed in the README
set -euo pipefail
cd "$(dirname "$0")"
sql() { docker exec -i lab-pg psql -q -v ON_ERROR_STOP=1 -U loginapp -d loginapp -tA "$@"; }

docker network inspect labnet >/dev/null 2>&1 || docker network create labnet >/dev/null
if ! docker inspect lab-pg >/dev/null 2>&1; then
  docker run -d --name lab-pg --network labnet -e POSTGRES_DB=loginapp -e POSTGRES_USER=loginapp \
    -e POSTGRES_PASSWORD=loginapp postgres:17 -c shared_preload_libraries=pg_stat_statements >/dev/null
fi
docker start lab-pg >/dev/null
# -h: wait for the real server, not the temporary one that Postgres runs while it sets itself up
until docker exec lab-pg pg_isready -q -h 127.0.0.1 -U loginapp -d loginapp; do sleep 1; done
sql -c "create extension if not exists pg_stat_statements" 2>/dev/null

docker rm -f lab-app >/dev/null 2>&1 || true
docker run -d --name lab-app --network labnet -p 8080:8080 \
  --cpus "${CPUS:-1}" --memory "${MEMORY:-512m}" --memory-swap "${MEMORY:-512m}" \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://lab-pg:5432/loginapp \
  -e SPRING_DATASOURCE_USERNAME=loginapp -e SPRING_DATASOURCE_PASSWORD=loginapp \
  -e APP_COOKIE_SECURE=false -e JAVA_TOOL_OPTIONS="${JVM_FLAGS:--XX:MaxRAMPercentage=75}" \
  -e LAB_NPLUSONE="${LAB_NPLUSONE:-true}" -e LAB_LIMITER_CLEANUP="${LAB_LIMITER_CLEANUP:-false}" \
  -e APP_LOGIN_WINDOW="${APP_LOGIN_WINDOW:-15m}" login-lab >/dev/null
printf 'Starting the app'
until curl -sf http://localhost:8080/actuator/health >/dev/null; do
  if [ "$(docker inspect -f '{{.State.Running}}' lab-app)" != true ]; then
    echo; docker logs --tail 20 lab-app; echo "The app stopped. Its last lines are above."; exit 1
  fi
  printf '.'; sleep 1
done
echo

if [ "$(sql -c 'select count(*) from users')" -lt 2000 ]; then
  echo "Creating 2,000 users and 1,000,000 login events..."
  sql < seed.sql
fi
echo "Ready: http://localhost:8080"
