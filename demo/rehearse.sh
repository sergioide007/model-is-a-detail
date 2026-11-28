#!/usr/bin/env bash
# Rehearsal of the Swagger walkthrough: the 7 steps in order, with the same users and examples as on stage,
# checking every "Try it" promise (status, fields and, with a log file, the log line it points at).
#   demo/run-app.sh fake > target/app.log 2>&1 &     then     demo/rehearse.sh target/app.log
#   demo/rehearse.sh                                  without a log file the log checks are skipped
# Uses the fake provider expectations (answeredBy fake): run it against demo/run-app.sh fake.
source "$(dirname "$0")/lib.sh"
LOG="${1:-}"; PASS=0; FAIL=0
ok()   { PASS=$((PASS+1)); printf '  \033[32mok\033[0m   %s\n' "$1"; }
ko()   { FAIL=$((FAIL+1)); printf '  \033[31mFAIL\033[0m %s  (got: %s)\n' "$1" "$2"; }
is()   { [ "$2" = "$3" ] && ok "$1" || ko "$1" "$2"; }
logs() { [ -n "$LOG" ] || { printf '  skip log: %s\n' "$1"; return; }; grep -q -- "$2" "$LOG" && ok "log: $1" || ko "log: $1" "no line matching $2"; }
field(){ node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{const v=process.argv[1].split(".").reduce((a,k)=>a==null?a:a[k],JSON.parse(s));console.log(Array.isArray(v)?v.join(","):v)})' "$1"; }
H()    { printf 'Authorization: Bearer %s' "$(token_for "$1")"; }
send() { curl -s -D "$STATE_DIR/h" -o "$STATE_DIR/b" -w '%{http_code}' -X POST "$BASE_URL/transfers" -H "$(H "$1")" \
           -H "Content-Type: application/json" -H "Idempotency-Key: $2" -d "$3"; }
body() { cat "$STATE_DIR/b"; }
until_decided() { for _ in $(seq 1 20); do s=$(curl -s -H "$(H ana.torres)" "$BASE_URL/transfers/$1" | field status); case $s in RECEIVED|SCREENING) sleep 0.5;; *) echo "$s"; return;; esac; done; echo "$s"; }
mkdir -p "$STATE_DIR"; K="wt-$(date +%s)"

echo "1. Request a transfer"
is "act2-cleared as rosa: 202" "$(send rosa "$K-a2" '{"sourceAccountId":"PE-001","targetAccountId":"PE-002","amount":500.00,"currency":"PEN"}')" 202
A2=$(body | field id); is "status RECEIVED" "$(body | field status)" RECEIVED
grep -qi "^location: /transfers/$A2" "$STATE_DIR/h" && ok "Location header" || ko "Location header" "$(grep -i location "$STATE_DIR/h")"
send rosa "$K-a2" '{"sourceAccountId":"PE-001","targetAccountId":"PE-002","amount":500.00,"currency":"PEN"}' >/dev/null
is "same Idempotency-Key, same id (TRF-2)" "$(body | field id)" "$A2"
logs "transfer.received with masked accounts" "transfer.received transferId=\"$A2\".*from=\"\*\*-001\" to=\"\*\*-002\""
is "GET: APPROVED within seconds" "$(until_decided "$A2")" APPROVED
logs "screening.decided with a ground code" "screening.decided transferId=\"$A2\".*ground=\"CLEAR_ASSESSMENT\""
logs "transfer.screened decidedBy screening-policy" "transfer.screened transferId=\"$A2\".*decidedBy=\"screening-policy\""
send rosa "$K-a3" '{"sourceAccountId":"PE-001","targetAccountId":"PE-002","amount":15000.00,"currency":"PEN"}' >/dev/null; A3=$(body | field id)
is "act3-review-threshold: HELD" "$(until_decided "$A3")" HELD
is "no-funds as luis: 202" "$(send luis "$K-nf" '{"sourceAccountId":"PE-003","targetAccountId":"PE-001","amount":900.00,"currency":"PEN"}')" 202
NF=$(body | field id)
is "not-your-account as rosa: 403" "$(send rosa "$K-ny" '{"sourceAccountId":"PE-003","targetAccountId":"PE-001","amount":100.00,"currency":"PEN"}')" 403

echo "2. Follow it"
send rosa "$K-d" '{"sourceAccountId":"PE-001","targetAccountId":"PE-002","amount":50.00,"currency":"PEN"}' >/dev/null; D=$(body | field id)
started=$(date +%s%N); st=$(curl -s -H "$(H rosa)" "$BASE_URL/transfers/$D/decision?waitSeconds=30" | field status); ms=$(( ($(date +%s%N)-started)/1000000 ))
is "decision?waitSeconds=30 answers decided" "$st" APPROVED
[ "$ms" -lt 5000 ] && ok "and answers when it decides (${ms} ms), not after 30 s" || ko "answers early" "${ms} ms"

echo "3. Why it was decided"
C=$(curl -s -H "$(H ana.torres)" "$BASE_URL/screenings/$A3")
is "15 000 PEN: decision HELD" "$(echo "$C" | field decision)" HELD
is "ground REVIEW_THRESHOLD" "$(echo "$C" | field ground)" REVIEW_THRESHOLD
is "promptReference present" "$(echo "$C" | field promptReference)" "transfer-screening@1.0.0"
[ -n "$(echo "$C" | field policyClauseIds)" ] && ok "policyClauseIds present" || ko "policyClauseIds" "$C"
is "answeredBy present" "$(echo "$C" | field answeredBy)" fake
is "policies/search as ana.torres: 200" "$(curl -s -o /dev/null -w '%{http_code}' -G -H "$(H ana.torres)" --data-urlencode 'situation=large transfer to a beneficiary the customer never paid before' "$BASE_URL/policies/search")" 200

echo "4. A person decides"
R=$(curl -s -X POST -H "$(H ana.torres)" "$BASE_URL/transfers/$A3/release")
is "release HELD as ana.torres: APPROVED" "$(echo "$R" | field status)" APPROVED
echo "$R" | field reason | grep -q ana.torres && ok "reviewer taken from the token" || ko "reviewer" "$(echo "$R" | field reason)"
is "release again: 409" "$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "$(H ana.torres)" "$BASE_URL/transfers/$A3/release")" 409
logs "transfer.reviewed decidedBy ana.torres" "transfer.reviewed transferId=\"$A3\".*decidedBy=\"ana.torres\""

echo "5. Move the money"
until_decided "$NF" >/dev/null
before=$(curl -s -H "$(H ops)" "$BASE_URL/accounts/PE-001" | field balance.amount)
is "settlements as ops: 200" "$(curl -s -o "$STATE_DIR/b" -w '%{http_code}' -X POST -H "$(H ops)" "$BASE_URL/settlements")" 200
after=$(curl -s -H "$(H ops)" "$BASE_URL/accounts/PE-001" | field balance.amount)
is "PE-001 lost 500 + 15 000 + 50" "$(node -e "console.log(($before)-($after))")" 15550
is "luis's 900 PEN ends REJECTED (TRF-6)" "$(curl -s -H "$(H ana.torres)" "$BASE_URL/transfers/$NF" | field status)" REJECTED
logs "transfer.settlement decidedBy settlement-batch" "transfer.settlement transferId=\"$A2\".*decidedBy=\"settlement-batch\""
logs "batch.run trigger api with elapsedMs" 'batch.run trigger="api" processed="[0-9]*" elapsedMs='
E=$(curl -s -N -m 10 -H "$(H rosa)" -H "Accept: text/event-stream" "$BASE_URL/transfers/$A2/events" | grep -c '^data:')
[ "$E" -ge 1 ] && ok "events after settlement: stream ends by itself ($E event)" || ko "events stream" "$E"

echo "6. What the model costs"
[ "$(curl -s -H "$(H ops)" "$BASE_URL/usage/summary" | field calls)" -gt 0 ] && ok "usage/summary: calls counted" || ko "usage" "0"

echo "7. The machine"
M=$(curl -s -H "$(H ops)" "$BASE_URL/runtime/memory")
[ "$(echo "$M" | field heap.usedMb)" -gt 0 ] && ok "runtime/memory as ops: heap used $(echo "$M" | field heap.usedMb) MB" || ko "runtime/memory" "$M"
is "outside a container, container is null" "$(echo "$M" | field container.usedMb)" null
is "rosa cannot see the machine: 403" "$(curl -s -o /dev/null -w '%{http_code}' -H "$(H rosa)" "$BASE_URL/runtime/memory")" 403
is "stream seconds=3: 3 readings" "$(curl -s -N -H "$(H ops)" "$BASE_URL/runtime/memory/stream?seconds=3" | grep -c '^data:')" 3
logs "runtime.started at boot" 'runtime.started processors='

echo; echo "passed $PASS, failed $FAIL"; [ "$FAIL" -eq 0 ]
