#!/usr/bin/env bash
# Local load test of the intake path (POST /transfers -> 202) against a running application.
#   demo/load.sh [seconds] [connections]        defaults: 20 s, 64 connections
# Every request carries a new Idempotency-Key, so every request creates a transfer.
# It measures intake only. Screening throughput is bounded by the worker settings and the model provider.
source "$(dirname "$0")/lib.sh"
DURATION="${1:-20}"; CONNECTIONS="${2:-64}"
app_is_up || { bad "Start the application first, for example: demo/run-app.sh fake"; exit 1; }
say "Intake load: ${DURATION}s, ${CONNECTIONS} connections, $BASE_URL/transfers"
TOOLS="$JAVA_PROJECT/target/load-tools"
[ -d "$TOOLS/node_modules/autocannon" ] || npm install --silent --prefix "$TOOLS" autocannon@7.15.0 >/dev/null
TOKEN="$(token_for rosa)" NODE_PATH="$TOOLS/node_modules" node "$DEMO_DIR/load.js" "$BASE_URL" "$DURATION" "$CONNECTIONS"
say "After the load"
curl -s -H "$(bearer ops)" "$BASE_URL/usage/summary"; echo
