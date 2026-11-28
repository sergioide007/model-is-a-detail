#!/usr/bin/env bash
# macOS/Linux counterpart of start-demo.ps1: backend on :8080 + React UI on :5173 with tokens for rosa, ana.torres and ops.
#   demo/start-demo.sh                 fake provider (default)
#   demo/start-demo.sh fake-down,fake  provider outage → automatic fallback
#   demo/start-demo.sh gemini          real provider (needs GEMINI_API_KEY in the environment)
# FRONTEND_DIR overrides the UI location (default: ../model-is-a-detail-fe next to this repo).
if [ -z "${JAVA_HOME:-}" ] || ! "$JAVA_HOME/bin/java" -version 2>&1 | grep -q '"25'; then
  for c in /opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home /usr/local/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home; do
    [ -x "$c/bin/java" ] && export JAVA_HOME="$c" && break
  done
fi
source "$(dirname "$0")/lib.sh"
CHAIN="${1:-fake}"; shift || true
FRONTEND_DIR="${FRONTEND_DIR:-$(cd "$JAVA_PROJECT/.." && pwd)/model-is-a-detail-fe}"
LOG="$JAVA_PROJECT/target/backend.log"
JAVA="$(java_bin)" || exit 1
[ -d "$FRONTEND_DIR" ] || { bad "No UI at $FRONTEND_DIR (set FRONTEND_DIR)."; exit 1; }
[ -f "$JAR" ] || { say "Building the jar first"; (cd "$JAVA_PROJECT" && ./mvnw -q -B -DskipTests package) || exit 1; }
app_is_up && { bad "Something already answers on $BASE_URL. Stop it first: lsof -ti :8080 | xargs kill"; exit 1; }
[ -d "$FRONTEND_DIR/node_modules" ] || (cd "$FRONTEND_DIR" && npm ci)

mint() { node "$DEMO_DIR/tokens.js" mint "$DEV_ISSUER_DIR" "$1" "$2" 3600; }
node "$DEMO_DIR/tokens.js" init "$DEV_ISSUER_DIR" >/dev/null

say "Backend  $BASE_URL   llm.chain=$CHAIN   log: $LOG"
# shellcheck disable=SC2046
"$JAVA" -jar "$JAR" "--llm.chain=$CHAIN" $(issuer_args) "$@" > "$LOG" 2>&1 &
BACKEND_PID=$!
trap 'kill $BACKEND_PID 2>/dev/null' EXIT INT TERM

for _ in $(seq 1 60); do
  curl -s -m 2 -o /dev/null -w '%{http_code}' "$BASE_URL/actuator/health/readiness" | grep -q 200 && break
  kill -0 $BACKEND_PID 2>/dev/null || { bad "Backend died. See $LOG"; exit 1; }
  sleep 1
done
curl -s -m 2 -o /dev/null -w '%{http_code}' "$BASE_URL/actuator/health/readiness" | grep -q 200 || { bad "Backend not ready. See $LOG"; exit 1; }
good "Backend ready (pid $BACKEND_PID). UI on http://localhost:5173 — Ctrl+C stops both."

export VITE_DEV_TOKEN="$(mint rosa customer)"
export VITE_ANALYST_TOKEN="$(mint ana.torres compliance_analyst)"
export VITE_OPS_TOKEN="$(mint ops operations)"
cd "$FRONTEND_DIR" && npm run dev
