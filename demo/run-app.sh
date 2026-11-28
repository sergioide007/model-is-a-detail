#!/usr/bin/env bash
# Usage: demo/run-app.sh [provider-chain] [extra spring arguments]
#   demo/run-app.sh                       scripted fake provider, no network
#   demo/run-app.sh gemini                one real provider
#   demo/run-app.sh nvidia,ollama         fallback chain
#   demo/run-app.sh fake-down             provider outage
#   demo/run-app.sh fake --usage.monthly-budget-usd=0     budget already spent
#   ISSUER=keycloak demo/run-app.sh gemini       tokens from Keycloak instead of the local dev issuer
source "$(dirname "$0")/lib.sh"
CHAIN="${1:-fake}"; shift || true
JAVA="$(java_bin)" || exit 1
[ -f "$JAR" ] || { say "Building the jar first (about 20 s)"; (cd "$JAVA_PROJECT" && ./mvnw -q -B -DskipTests package) || exit 1; }
app_is_up && { bad "Something already answers on $BASE_URL. Stop it first."; exit 1; }
say "llm.chain = $CHAIN   identity = $ISSUER (ISSUER=keycloak for Keycloak)"
say "API      $BASE_URL        Swagger UI  $BASE_URL/swagger-ui.html"
# shellcheck disable=SC2046
exec "$JAVA" -jar "$JAR" "--llm.chain=$CHAIN" $(issuer_args) "$@"
