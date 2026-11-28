#!/usr/bin/env bash
# Shared helpers for the demo scripts. Source this file; do not run it.

DEMO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAVA_PROJECT="$(cd "$DEMO_DIR/.." && pwd)"
BASE_URL="${BANK_URL:-http://localhost:8080}"
STATE_DIR="$JAVA_PROJECT/target/demo-state"
JAR="$JAVA_PROJECT/target/model-is-a-detail-1.0.0-SNAPSHOT.jar"

say()  { printf '\033[1;36m%s\033[0m\n' "$*"; }
good() { printf '\033[1;32m%s\033[0m\n' "$*"; }
warn() { printf '\033[1;33m%s\033[0m\n' "$*"; }
bad()  { printf '\033[1;31m%s\033[0m\n' "$*"; }

java_bin() {
  if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then echo "$JAVA_HOME/bin/java"; return; fi
  bad "JAVA_HOME does not point to a JDK 25. In Git Bash: export JAVA_HOME=\"/c/Program Files/Java/jdk-25.0.5.0.3\""
  return 1
}

json() { node "$DEMO_DIR/json.js" "$@"; }

app_is_up() { curl -s -m 2 -o /dev/null "$BASE_URL/usage/summary"; }

stop_process() {
  local pid="$1" winpid
  winpid="$(cat "/proc/$pid/winpid" 2>/dev/null || true)"
  if [ -n "$winpid" ]; then taskkill //F //PID "$winpid" >/dev/null 2>&1; else kill "$pid" 2>/dev/null; fi
}

# Identity. ISSUER=dev (default): a local key pair under target/dev-issuer, no container needed.
# ISSUER=keycloak: tokens from the Keycloak realm "bank" (docker compose up -d keycloak).
ISSUER="${ISSUER:-dev}"
KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8180}"
DEV_ISSUER_DIR="$JAVA_PROJECT/target/dev-issuer"

native_path() { if command -v cygpath >/dev/null 2>&1; then cygpath -m "$1"; else echo "$1"; fi; }

issuer_args() {
  if [ "$ISSUER" = keycloak ]; then
    echo "--security.issuer=$KEYCLOAK_URL/realms/bank --security.jwk-set-uri=$KEYCLOAK_URL/realms/bank/protocol/openid-connect/certs"
  else
    node "$DEMO_DIR/tokens.js" init "$DEV_ISSUER_DIR"
    echo "--security.issuer=urn:model-is-a-detail:dev-issuer --security.public-key-location=file:$(native_path "$DEV_ISSUER_DIR")/public.pem"
  fi
}

roles_of() { case "$1" in ana.torres) echo compliance_analyst;; ops) echo operations;; *) echo customer;; esac; }
owner_of() { case "$1" in PE-002) echo tornillo;; PE-003) echo luis;; *) echo rosa;; esac; }

token_for() {
  local user="$1" variant="${2:-}"
  if [ "$ISSUER" = keycloak ] && [ -z "$variant" ]; then
    curl -s -X POST "$KEYCLOAK_URL/realms/bank/protocol/openid-connect/token" -d grant_type=password \
      -d client_id=bank-cli -d "username=$user" -d "password=demo-password-$user" | json get access_token
  else
    node "$DEMO_DIR/tokens.js" init "$DEV_ISSUER_DIR"
    node "$DEMO_DIR/tokens.js" mint "$DEV_ISSUER_DIR" "$user" "$(roles_of "$user")" 900 $variant
  fi
}

bearer() { printf 'Authorization: Bearer %s' "$(token_for "$@")"; }
