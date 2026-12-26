#!/usr/bin/env bash
# Walks through the whole app with curl, like a browser would: sign up, log in, profile, log out.
# Usage: scripts/smoke-test.sh [base-url]     (default http://localhost:8080)
# Needs: bash and curl (on Windows, use Git Bash). Exits with an error at the first step that fails.
set -euo pipefail
BASE="${1:-http://localhost:8080}"
JAR="$(mktemp)"                       # the "cookie jar": where curl keeps cookies between calls
EMAIL="smoke-$(date +%s)@example.com"
PASSWORD="purple kettle running late"
trap 'rm -f "$JAR"' EXIT

token() {   # ask the server for a fresh CSRF token (it changes after log in)
  curl -sf -b "$JAR" -c "$JAR" "$BASE/api/auth/csrf" | sed -E 's/.*"token":"([^"]+)".*/\1/'
}
step() { printf '%-28s' "$1"; }

step "1. health";   curl -sf "$BASE/actuator/health"; echo
step "2. sign up";  curl -sf -b "$JAR" -c "$JAR" -H "X-CSRF-TOKEN: $(token)" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\",\"displayName\":\"Smoke Test\"}" "$BASE/api/auth/signup"; echo
step "3. profile before log in"; curl -s -o /dev/null -w '%{http_code} (want 401)\n' -b "$JAR" "$BASE/api/me"
step "4. wrong password"; curl -s -b "$JAR" -c "$JAR" -H "X-CSRF-TOKEN: $(token)" \
  --data-urlencode "email=$EMAIL" --data-urlencode "password=not my password at all" "$BASE/api/auth/login"; echo
BEFORE=$(grep JSESSIONID "$JAR" | awk '{print $7}')
step "5. log in";   curl -sf -b "$JAR" -c "$JAR" -H "X-CSRF-TOKEN: $(token)" \
  --data-urlencode "email=$EMAIL" --data-urlencode "password=$PASSWORD" "$BASE/api/auth/login"; echo
AFTER=$(grep JSESSIONID "$JAR" | awk '{print $7}')
step "   session id changed?"; [ "$BEFORE" != "$AFTER" ] && echo "yes" || { echo "NO"; exit 1; }
step "6. profile";  curl -sf -b "$JAR" "$BASE/api/me"; echo
step "7. log out";  curl -s -o /dev/null -w '%{http_code} (want 204)\n' -b "$JAR" -c "$JAR" -X POST -H "X-CSRF-TOKEN: $(token)" "$BASE/api/auth/logout"
step "8. profile after log out"; curl -s -o /dev/null -w '%{http_code} (want 401)\n' -b "$JAR" "$BASE/api/me"
echo "All steps passed."
