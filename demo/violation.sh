#!/usr/bin/env bash
# Live proof that the architecture rules are enforced by the build.
#   demo/violation.sh plant   adds an untracked class in usage/domain that imports JPA EntityManager
#   demo/violation.sh run     runs only the architecture tests (about 15 s): ARC-1 fails and names the class
#   demo/violation.sh undo    removes the class; the build is green again
source "$(dirname "$0")/lib.sh"
LEAK="$JAVA_PROJECT/src/main/java/com/codigosintetico/llmport/usage/domain/LeakedFramework.java"

plant() {
  cat > "$LEAK" <<'JAVA'
package com.codigosintetico.llmport.usage.domain;

import jakarta.persistence.EntityManager;

class LeakedFramework {

    EntityManager entityManager;
}
JAVA
  warn "Planted usage/domain/LeakedFramework.java (a domain class that imports JPA EntityManager)."
}

run_rules() { (cd "$JAVA_PROJECT" && ./mvnw -B test -Dtest=ArchitectureTest 2>&1 | grep -a -E "Tests run:|ARC_|was violated|LeakedFramework|BUILD" | cut -c1-220); }

undo() { rm -f "$LEAK"; good "Removed. git status must be clean again."; }

case "${1:-}" in
  plant) plant;;
  run)   run_rules;;
  undo)  undo;;
  *)     echo "usage: demo/violation.sh plant | run | undo"; exit 1;;
esac
