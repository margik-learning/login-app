#!/usr/bin/env bash
# Runs one k6 script from lab/k6 against the lab app.
#   ./load.sh admin.js              30 seconds with the script's own number of users
#   VUS=1 DUR=30s ./load.sh admin.js
#   RATE=100 ./load.sh steps.js
set -euo pipefail
cd "$(dirname "$0")"
args=()
for v in VUS DUR RATE; do [ -n "${!v:-}" ] && args+=(-e "$v=${!v}"); done
docker run --rm --network labnet -v "$PWD/k6:/s" ${args[@]+"${args[@]}"} grafana/k6 run --quiet \
  --summary-trend-stats 'med,p(95),p(99),max' "/s/${1:?Which script? For example: ./load.sh admin.js}"
