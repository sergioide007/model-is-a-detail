#!/usr/bin/env bash
# The same jar inside a container with a memory limit and no swap, as in a Kubernetes pod:
# what the JVM detects and what the kernel charges.
#   demo/container.sh [memory-limit] [cpus] [provider-chain]     defaults: 768m 2 fake
# Then, in another terminal: demo/live.sh memory 60   and   demo/load.sh 20 64
source "$(dirname "$0")/lib.sh"
LIMIT="${1:-768m}"; CPUS="${2:-2}"; CHAIN="${3:-fake}"; IMAGE="model-is-a-detail:1.0.0-SNAPSHOT"
command -v docker >/dev/null 2>&1 || { bad "docker is not on the PATH (Docker Desktop: resources/bin)"; exit 1; }
app_is_up && { bad "Something already answers on $BASE_URL. Stop it first."; exit 1; }
[ -f "$JAR" ] || { say "Building the jar first (about 20 s)"; (cd "$JAVA_PROJECT" && ./mvnw -q -B -DskipTests package) || exit 1; }
say "Building image $IMAGE from $JAR"
docker build -q -t "$IMAGE" "$JAVA_PROJECT" >/dev/null || exit 1
node "$DEMO_DIR/tokens.js" init "$DEV_ISSUER_DIR"
ENV_FILE=(); [ -f "$JAVA_PROJECT/../.env" ] && ENV_FILE=(--env-file "$(native_path "$JAVA_PROJECT/../.env")")
say "docker run --memory=$LIMIT --cpus=$CPUS   llm.chain=$CHAIN   identity=dev issuer   $BASE_URL"
MSYS_NO_PATHCONV=1 exec docker run --rm --name model-is-a-detail --memory="$LIMIT" --memory-swap="$LIMIT" --cpus="$CPUS" -p 8080:8080 \
  "${ENV_FILE[@]}" -v "$(native_path "$DEV_ISSUER_DIR"):/keys:ro" \
  -e SECURITY_ISSUER=urn:model-is-a-detail:dev-issuer -e SECURITY_PUBLIC_KEY_LOCATION=file:/keys/public.pem \
  -e LLM_CHAIN="$CHAIN" "$IMAGE"
