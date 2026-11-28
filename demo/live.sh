#!/usr/bin/env bash
# Commands for the live demo, one short line each. The app must be running (demo/run-app.sh).
source "$(dirname "$0")/lib.sh"
mkdir -p "$STATE_DIR"

remember() { printf '%s' "$2" > "$STATE_DIR/$1"; }
recall()   { cat "$STATE_DIR/$1" 2>/dev/null; }
last_id()  { local id="${1:-$(recall id)}"; [ -n "$id" ] || { bad "No transfer yet. Run: demo/live.sh request"; exit 1; }; echo "$id"; }
post()     { curl -s -X POST "$BASE_URL$1" -H "Content-Type: application/json" -H "$(bearer "$3")" "${@:4}" -d "$2"; }
get()      { curl -s -H "$(bearer "$2")" "${@:3}" "$BASE_URL$1"; }
code()     { curl -s -o /dev/null -w "   HTTP %{http_code}\n" "$@"; }

send_transfer() {
  local key="$1" amount="$2" from="$3" to="$4" body
  body="{\"sourceAccountId\":\"$from\",\"targetAccountId\":\"$to\",\"amount\":$amount,\"currency\":\"PEN\"}"
  post /transfers "$body" "$(owner_of "$from")" -H "Idempotency-Key: $key"
}

cmd_request() {
  local amount="${1:-500}" from="${2:-PE-001}" to="${3:-PE-002}" key reply
  key="live-$(date +%s)-$RANDOM"
  reply="$(send_transfer "$key" "$amount" "$from" "$to")"
  remember key "$key"; remember args "$amount $from $to"
  remember id "$(echo "$reply" | json get id)" 2>/dev/null
  echo "$reply" | json transfer
}

cmd_retry() {
  local args reply
  args="$(recall args)"; [ -n "$args" ] || { bad "No transfer yet."; exit 1; }
  # shellcheck disable=SC2086
  reply="$(send_transfer "$(recall key)" $args)"
  echo "$reply" | json transfer
  good "Same Idempotency-Key, same transfer id: no second transfer was created."
}

cmd_watch() {
  local id status started=$SECONDS
  id="$(last_id "${1:-}")"
  while true; do
    status="$(get "/transfers/$id" ana.torres | json get status)"
    printf '\r  %-10s %3ss' "$status" "$((SECONDS - started))"
    case "$status" in APPROVED|HELD|REJECTED|SETTLED) break;; esac
    [ $((SECONDS - started)) -gt 90 ] && { echo; bad "Still $status after 90 s. See docs/talk/guia-del-ponente.md, section Si algo falla."; exit 1; }
    sleep 1
  done
  echo; get "/transfers/$id" ana.torres | json transfer
}

follower() { local from; from="$(recall args | awk '{print $2}')"; if [ -n "$from" ]; then owner_of "$from"; else echo ana.torres; fi; }

cmd_stream() {
  local id; id="$(last_id "${1:-}")"
  say "GET /transfers/$id/events as $(follower): a Flux, one Server-Sent Event per status change"
  curl -N -s -H "$(bearer "$(follower)")" -H "Accept: text/event-stream" "$BASE_URL/transfers/$id/events" |
    while IFS= read -r line; do
      case "$line" in data:*) printf '  %s  %s\n' "$(date +%T)" "$(printf '%s' "${line#data:}" | json get status)";; esac
    done
  good "The stream ended by itself at a final status (REJECTED or SETTLED) or after transfer.follow.max-duration."
}

cmd_decision() {
  local id; id="$(last_id "${1:-}")"
  say "GET /transfers/$id/decision as $(follower): a Mono, one answer when screening decides (at most ${2:-30} s)"
  get "/transfers/$id/decision?waitSeconds=${2:-30}" "$(follower)" | json transfer
}

cmd_why()      { get "/screenings/$(last_id "${1:-}")" ana.torres | json screening; }
cmd_settle()   { post /settlements '{}' ops | json settlement; }
cmd_release()  { post "/transfers/$(last_id "${1:-}")/release" '{}' ana.torres | json transfer; }
cmd_reject()   { post "/transfers/$(last_id "${1:-}")/reject" '{}' ana.torres | json transfer; }
cmd_usage()    { get /usage/summary ops | json usage; }
cmd_search()   { get /policies/search ana.torres -G --data-urlencode "situation=${1:?usage: live.sh search \"text\"}" | json clauses; }
cmd_balances() { for a in PE-001 PE-002 PE-003; do get "/accounts/$a" ana.torres | json account; done; }

cmd_attack() {
  say "1. No token at all";                          code "$BASE_URL/accounts/PE-001"
  say "2. Expired token";                            code -H "$(bearer rosa --expired)" "$BASE_URL/accounts/PE-001"
  say "3. rosa edits her token to become analyst";   code -H "$(bearer rosa --tampered)" "$BASE_URL/usage/summary"
  say "4. luis sends money from rosa's account";     code -X POST -H "$(bearer luis)" -H "Content-Type: application/json" \
    -H "Idempotency-Key: attack-$RANDOM" -d '{"sourceAccountId":"PE-001","targetAccountId":"PE-003","amount":100,"currency":"PEN"}' "$BASE_URL/transfers"
  say "5. rosa asks for luis's account";             code -H "$(bearer rosa)" "$BASE_URL/accounts/PE-003"
  say "6. rosa tries to run the settlement batch";   code -X POST -H "$(bearer rosa)" "$BASE_URL/settlements"
  good "Expected: 401, 401, 401, 403, 404, 403. 401 and 403 are logged as security.* in terminal A; the 404 is deliberate: it does not reveal the account exists."
}

cmd_token() {
  local user="${1:-rosa}" token
  if [ "$ISSUER" = keycloak ]; then token="$(token_for "$user")"
  else node "$DEMO_DIR/tokens.js" init "$DEV_ISSUER_DIR"; token="$(node "$DEMO_DIR/tokens.js" mint "$DEV_ISSUER_DIR" "$user" "$(roles_of "$user")" 3600)"; fi
  if command -v clip.exe >/dev/null 2>&1; then printf '%s' "$token" | clip.exe; good "Token of $user ($(roles_of "$user")) copied: paste it in Swagger UI > Authorize"
  else echo "$token"; fi
}

cmd_memory() {
  local seconds="${1:-30}"
  say "GET /runtime/memory/stream as ops: one reading per second for ${seconds}s (heap used/max, container used/limit)"
  curl -N -s -H "$(bearer ops)" -H "Accept: text/event-stream" "$BASE_URL/runtime/memory/stream?seconds=$seconds" |
    while IFS= read -r line; do case "$line" in data:*) printf '%s' "${line#data:}" | json memory;; esac; done
}

cmd_urls() {
  say "Swagger UI   $BASE_URL/swagger-ui.html"
  say "OpenAPI      $BASE_URL/v3/api-docs"
  say "Catalogue    docs/api/README.md"
  say "Health       $BASE_URL/actuator/health/readiness (8081 with the kubernetes profile)"
}

cmd_help() {
  cat <<'HELP'
demo/live.sh request [amount] [from] [to]   POST /transfers (default 500 PE-001 PE-002)
demo/live.sh retry                          same Idempotency-Key again
demo/live.sh watch [id]                     poll until the worker decides
demo/live.sh stream [id]                    follow it live: SSE stream (Flux) until a final status
demo/live.sh decision [id] [seconds]        one answer when screening decides (Mono, long poll)
demo/live.sh why [id]                       the screening case: reason, clauses, prompt, provider
demo/live.sh settle                         run the settlement batch now
demo/live.sh release [id]                   analyst ana.torres releases a HELD transfer (reviewer taken from the token)
demo/live.sh reject [id]                    analyst ana.torres rejects a HELD transfer
demo/live.sh attack                         six requests the API must refuse (401, 403, 404)
demo/live.sh token [user]                   token for Swagger UI > Authorize, copied to the clipboard (1 h local, 5 min Keycloak)
demo/live.sh memory [seconds]               live memory of the instance: heap, non-heap, container (default 30 s)
demo/live.sh balances | usage | urls
demo/live.sh search "text"                  policy clauses nearest to a situation
HELP
}

"cmd_${1:-help}" "${@:2}"
