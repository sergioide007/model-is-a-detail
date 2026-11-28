#!/usr/bin/env bash
# Scores providers on the labelled cases (src/test/resources/evaluation/cases.json) and prints the report.
#   demo/eval.sh fake,fake-suspicious,fake-prose,fake-down      no network: shows the harness catching bad models
#   demo/eval.sh gemini,nvidia                                   real providers (needs their API keys exported)
#   demo/eval.sh                                                 every real provider that has a key
#   REPEAT=3 demo/eval.sh gemini                                 run each case 3 times to expose instability
#   ENFORCE=false demo/eval.sh fake                              print the report without failing on the gate
# The report is also written to target/evaluation/report.md.
source "$(dirname "$0")/lib.sh"
PROVIDERS="${1:-}"
say "Evaluating: ${PROVIDERS:-every real provider with a key}   repetitions = ${REPEAT:-1}"
cd "$JAVA_PROJECT" && exec ./mvnw -q -B test -Dtest=ModelEvaluationTest -Deval=true \
    -Deval.providers="$PROVIDERS" -Deval.repetitions="${REPEAT:-1}" -Deval.enforce="${ENFORCE:-true}"
