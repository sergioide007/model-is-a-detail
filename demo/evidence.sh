#!/usr/bin/env bash
# Regenerates the evidence that the talk relies on, as plain text files.
#   demo/evidence.sh [output-dir] [--load]     default output: java/target/evidence/<date>
# Steps: full build (tests per class), e2e scenarios, a sample of business logs, a privacy
# scan of every application log, the architecture rule failing on a planted violation, and,
# with --load, an intake load test. Never calls a real model provider.
source "$(dirname "$0")/lib.sh"
OUT="${1:-$JAVA_PROJECT/target/evidence/$(date +%F)}"; [ "${1:-}" = "--load" ] && OUT="$JAVA_PROJECT/target/evidence/$(date +%F)"
LOAD=""; for arg in "$@"; do [ "$arg" = "--load" ] && LOAD=yes; done
mkdir -p "$OUT"
plain() { sed -r 's/\x1b\[[0-9;]*m//g'; }
FORBIDDEN='Rosa Quispe|Ferreteria El Tornillo|Luis Mamani|PE-00[0-9]|nvapi-|AIza|sk-ant-|You screen bank transfers'

build() {
  say "1/5 Build: ./mvnw verify"
  (cd "$JAVA_PROJECT" && ./mvnw -B verify > "$OUT/build-full.log" 2>&1); local status=$?
  { echo "./mvnw -B verify   exit=$status   $(date -Iseconds)"; grep -a -E "Tests run:.*Fail" "$OUT/build-full.log" | tail -1
    for report in "$JAVA_PROJECT"/target/surefire-reports/TEST-*.xml; do
      printf '%4s  %s\n' "$(grep -o 'tests="[0-9]*"' "$report" | head -1 | tr -dc 0-9)" "$(basename "$report" .xml | sed 's/TEST-com.codigosintetico.llmport.//')"
    done; } > "$OUT/1-build.txt"
  rm -f "$OUT/build-full.log"
}

e2e() {
  say "2/5 End to end: demo/e2e.sh"
  "$DEMO_DIR/e2e.sh" 2>&1 | plain > "$OUT/e2e-full.log"
  { grep -a -E "^(PASS|FAIL)|scenarios passed|failed\." "$OUT/e2e-full.log"
    grep -a -E "assertions" "$OUT/e2e-full.log" | sed 's/^/  /'; } > "$OUT/2-e2e.txt"
  rm -f "$OUT/e2e-full.log"
}

logs() {
  say "3/5 Business log sample and privacy scan"
  grep -a -E "journal\.|llm\.provider|http\.access" "$JAVA_PROJECT/target/e2e-happy-and-rules.log" | plain | head -25 > "$OUT/3-log-sample.txt"
  grep -a -E "WARN|ERROR" "$JAVA_PROJECT"/target/e2e-{provider-down,budget-spent,broken-contract}.log | plain \
    | grep -v DocAppInitializer | sed 's|.*/target/||' >> "$OUT/3-log-sample.txt"
  { echo "Pattern: $FORBIDDEN"
    for log in "$JAVA_PROJECT"/target/e2e-[a-z]*-*.log; do
      printf '%5s matches  %s\n' "$(grep -a -c -E "$FORBIDDEN" "$log")" "$(basename "$log")"
    done; } > "$OUT/4-privacy-scan.txt"
}

architecture() {
  say "4/5 Architecture rule on a planted violation"
  { "$DEMO_DIR/violation.sh" plant; "$DEMO_DIR/violation.sh" run; "$DEMO_DIR/violation.sh" undo; } 2>&1 | plain > "$OUT/5-architecture-violation.txt"
}

load() {
  [ -n "$LOAD" ] || return 0
  say "5/5 Intake load test"
  "$(java_bin)" -jar "$JAR" --llm.chain=fake > "$OUT/load-app.log" 2>&1 & local app=$!
  for _ in $(seq 1 60); do app_is_up && break; sleep 1; done
  "$DEMO_DIR/load.sh" 20 64 2>&1 | plain | tail -16 > "$OUT/6-load.txt"
  stop_process "$app"; rm -f "$OUT/load-app.log"
}

build; e2e; logs; architecture; load
good "Evidence written to $OUT"; ls -1 "$OUT"
