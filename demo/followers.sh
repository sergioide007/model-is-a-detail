#!/usr/bin/env bash
# Thousands of clients follow transfers live over SSE while an analyst rejects them; measures push latency.
#   demo/followers.sh [followers] [transfers]        defaults: 5000 followers over 20 held transfers
# Redis pub/sub path: docker compose up -d redis; demo/run-app.sh fake --storage.transfer-feed=redis
source "$(dirname "$0")/lib.sh"
FOLLOWERS="${1:-5000}"; TRANSFERS="${2:-20}"
app_is_up || { bad "Start the application first, for example: demo/run-app.sh fake"; exit 1; }
say "$FOLLOWERS followers over $TRANSFERS held transfers, $BASE_URL/transfers/{id}/events"
node "$DEMO_DIR/followers.js" "$BASE_URL" "$(token_for rosa)" "$(token_for ana.torres)" "$FOLLOWERS" "$TRANSFERS"
