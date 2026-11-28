#!/usr/bin/env bash
# End-to-end run of the Postman collection with newman, one application start per scenario.
#   demo/e2e.sh                       all scenarios with fake providers: no network, no cost (about 2 minutes)
#   demo/e2e.sh --real gemini         folders A and B against ONE real provider chain (one model call)
#   demo/e2e.sh --real nvidia,ollama  idem
#   ISSUER=keycloak demo/e2e.sh       tokens from Keycloak (docker compose up -d keycloak) instead of the dev issuer
# Exit status is not zero when any scenario fails. Application logs: java/target/e2e-<scenario>.log
source "$(dirname "$0")/lib.sh"
PORT="${PORT:-8080}"; BASE_URL="http://localhost:$PORT"
COLLECTION="$JAVA_PROJECT/../docs/api/postman/screened-transfers.collection.json"
ENVIRONMENT="$JAVA_PROJECT/../docs/api/postman/screened-transfers.environment.json"
JAVA="$(java_bin)" || exit 1
RESULTS=(); APP=""

newman_cmd() { if command -v newman >/dev/null 2>&1; then newman "$@"; else npx --yes newman@6.2.3 "$@"; fi; }
folder_named() { node -e 'const c=require(process.argv[1]);console.log(c.item.find(i=>i.name.startsWith(process.argv[2]+". ")).name)' "$(cd "$(dirname "$COLLECTION")" && pwd)/$(basename "$COLLECTION")" "$1"; }

start_app() {
  local name="$1"; shift
  "$JAVA" -jar "$JAR" "--server.port=$PORT" $(issuer_args) "$@" > "$JAVA_PROJECT/target/e2e-$name.log" 2>&1 &
  APP=$!
  for _ in $(seq 1 60); do app_is_up && return 0; sleep 1; done
  bad "The application did not start; see target/e2e-$name.log"; return 1
}

stop_app() { [ -n "$APP" ] && stop_process "$APP"; APP=""; sleep 2; }

run_scenario() {
  local name="$1" args="$2"; shift 2
  local folders=() letter
  for letter in "$@"; do folders+=(--folder "$(folder_named "$letter")"); done
  say "=== $name   ($args)   folders: $*"
  # shellcheck disable=SC2086
  local auth=(--env-var "token_rosa=$(token_for rosa)" --env-var "token_tornillo=$(token_for tornillo)"
    --env-var "token_luis=$(token_for luis)" --env-var "token_analyst=$(token_for ana.torres)"
    --env-var "token_ops=$(token_for ops)" --env-var "token_expired=$(token_for rosa --expired)"
    --env-var "token_tampered=$(token_for rosa --tampered)")
  start_app "$name" $args || { RESULTS+=("FAIL  $name (did not start)"); return; }
  if newman_cmd run "$COLLECTION" -e "$ENVIRONMENT" --env-var "baseUrl=$BASE_URL" "${auth[@]}" "${folders[@]}" --color on --reporters cli --disable-unicode; then
    RESULTS+=("PASS  $name")
  else
    RESULTS+=("FAIL  $name   (log: java/target/e2e-$name.log)")
  fi
  stop_app
}

summary() {
  say "=== Summary"
  printf '%s\n' "${RESULTS[@]}"
  printf '%s\n' "${RESULTS[@]}" | grep -q '^FAIL' && { bad "Some scenarios failed."; return 1; }
  good "All scenarios passed."
}

trap stop_app EXIT
[ -f "$JAR" ] || (cd "$JAVA_PROJECT" && ./mvnw -q -B -DskipTests package) || exit 1
app_is_up && { bad "Port $PORT is already in use by a running application. Stop it first."; exit 1; }

if [ "${1:-}" = "--real" ]; then
  warn "Real providers: this makes one model call (folder B). Free tiers are small; do not repeat in a loop."
  run_scenario "real-${2:?usage: e2e.sh --real <chain>}" "--llm.chain=$2" A B M
  summary; exit $?
fi

run_scenario "happy-and-rules"  "--llm.chain=fake" A B C D E F G M
run_scenario "provider-down"    "--llm.chain=fake-down" H
run_scenario "model-flags-it"   "--llm.chain=fake-suspicious" I
run_scenario "broken-contract"  "--llm.chain=fake-prose" J
run_scenario "budget-spent"     "--llm.chain=fake --usage.monthly-budget-usd=0" K
run_scenario "fallback-chain"   "--llm.chain=fake-down,fake" L
summary
