#!/usr/bin/env bash
# Usage: demo/preflight.sh [--models]
#   --models also checks that the model ids in application.yml exist in the provider catalogues
#   (catalogue reads only; no generation, no quota).
source "$(dirname "$0")/lib.sh"
FAILED=0
check() { if eval "$2" >/dev/null 2>&1; then good "PASS  $1"; else bad "FAIL  $1   -> $3"; FAILED=1; fi; }
note()  { warn "NOTE  $1"; }

check "JDK 25 in JAVA_HOME" '"$(java_bin)" -version 2>&1 | grep -q "\"25\."' 'export JAVA_HOME="/c/Program Files/Java/jdk-25.0.5.0.3"'
check "Jar is built" '[ -f "$JAR" ]' "cd java && ./mvnw -q -DskipTests package"
check "Jar is newer than the sources" '[ -z "$(find "$JAVA_PROJECT/src" -newer "$JAR" -type f | head -1)" ]' "rebuild: the jar is older than the code"
check "Port 8080 is free" '! app_is_up' 'an old instance is running; stop it (guide, section "Si algo falla")'
check "Node is available (demo scripts)" 'command -v node' "install Node"
check "Newman is installed (e2e)" 'command -v newman' "npm install -g newman@6.2.3"
check "Free disk space over 3 GB on C:" '[ "$(df -k /c | awk "NR==2{print int(\$4/1048576)}")" -ge 3 ]' "free some space; Docker and builds need it"
check ".env has a Gemini key" 'grep -q "^GEMINI_API_KEY=.\+" "$JAVA_PROJECT/../.env"' "add GEMINI_API_KEY to .env"
check ".env has an NVIDIA key" 'grep -q -E "^NVID(I|E)A_API_KEY=.+" "$JAVA_PROJECT/../.env"' "add NVIDIA_API_KEY to .env"
check "Internet reaches NVIDIA" '[ "$(curl -s -m 8 -o /dev/null -w "%{http_code}" https://integrate.api.nvidia.com/v1/models)" != "000" ]' "no network: use LLM_CHAIN ollama or fake"
check "Internet reaches Gemini" '[ "$(curl -s -m 8 -o /dev/null -w "%{http_code}" https://generativelanguage.googleapis.com/v1beta/models)" != "000" ]' "no network: use ollama or fake"
check "Ollama answers with llama3.2:3b" 'curl -s -m 3 localhost:11434/api/tags | grep -q "llama3.2:3b"' "start Ollama; ollama pull llama3.2:3b"
if command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; then good "PASS  Docker engine is up (only needed for stores and container tests)"; else note "Docker is not reachable; the demo does not need it"; fi
[ "${1:-}" = "--models" ] && { say "Model ids in application.yml against the catalogues"; node "$DEMO_DIR/check-models.js" || FAILED=1; }
[ "$FAILED" -eq 0 ] && good "Ready." || bad "Fix the FAIL lines above before going on stage."
exit "$FAILED"
