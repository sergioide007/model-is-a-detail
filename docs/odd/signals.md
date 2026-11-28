# Observability: what this system tells you, and what it does not yet

Status: Logs done, metrics and traces pending (2026-11-11). Decision: ADR 0010. Rules: OBS-1..5.

Observability-driven development asks, before writing a feature, "how will I know in
production that it works?". These are the answers the code gives today.

| Question | Where the answer is |
|---|---|
| What happened to transfer X, in order? | Search the logs for its `transferId`: `transfer.received` → `llm.charged` → `screening.decided` → `transfer.screened` → `transfer.settlement` or `transfer.reviewed`. |
| Why was it held or approved? | `screening.decided`: `decision`, `ground`, `tierRequested`, `answeredBy`, `prompt`, `policyClauses`. Full reason: `GET /screenings/{transferId}`. |
| Who decided? | `decidedBy` on the transfer events: `screening-policy`, `settlement-batch` or the reviewer's name. Never the model. |
| Which provider failed, and why? | `llm.provider_failed` (`WARN`) with provider, tier, elapsed time and the redacted error; `llm.provider_unsupported` at startup. |
| What did each call cost? | `llm.charged`: provider, model, tier, latency, tokens, cost. Totals: `GET /usage/summary`. |
| Is the budget biting? | `budget.downgraded` and `budget.denied` (`WARN`). |
| Which request did this? | `X-Request-Id` in the response, and in every line of that request. |
| Is the worker screening? Did the batch run? | `worker.cycle screened=N elapsedMs=T`, `batch.run processed=N elapsedMs=T`; rollbacks: `settlement.chunk_rolled_back` (`WARN`). |
| What did this instance detect, and is it running out of memory? | `runtime.started` (processors, memory, heap max, container limit); `runtime.memory_pressure` (`WARN`) before the kernel kills the pod. Live: `GET /runtime/memory` or `demo/live.sh memory`. |
| Which pod wrote this line? | With `json-logs`: `service.node.name` (the pod name, from `HOSTNAME`). |

## Event catalogue

| Logger | Event (message) | Level | Fields |
|---|---|---|---|
| `journal.transfer` | `transfer.received`, `transfer.received_again`, `transfer.screened`, `transfer.settlement`, `transfer.reviewed` | INFO | `transferId`, `status`, `amount`, `currency`, `from`, `to` (masked), `decidedBy` |
| `journal.transfer` | `transfer.screening_failed` | ERROR | + `errorType`, `error` (redacted) |
| `journal.transfer` | `settlement.chunk_rolled_back` | WARN | `transfers` |
| `journal.screening` | `screening.decided` | INFO, WARN if `NOT_ASSESSED` | `transferId`, `decision`, `ground`, `tierRequested`, `answeredBy`, `prompt`, `policyClauses` |
| `journal.usage` | `llm.charged` | INFO | `provider`, `model`, `tier`, `latencyMs`, `tokensIn`, `tokensOut`, `costUsd` |
| `journal.usage` | `budget.downgraded`, `budget.denied` | WARN | `requested`, `granted`, `why` |
| `llm.provider` | `llm.chain` / `llm.provider_unsupported` / `llm.provider_failed` | INFO / WARN / WARN | `providers` / `provider`, `reason` / `provider`, `tier`, `elapsedMs`, `error` |
| `http.access` | `http.request` | DEBUG for successful `GET`, INFO otherwise | `method`, `path` (no query string), `status`, `durationMs` |
| `security` | `security.unauthenticated` / `security.forbidden` | WARN | `method`, `path`, `reason` (never the token) |
| `worker.screening` / `batch.settlement` | `worker.cycle` / `batch.run` | INFO | `screened` / `trigger` (`cron` or `api`), `processed`, `elapsedMs` |
| `runtime.jvm` | `runtime.started` | INFO | `processors`, `machineMb`, `heapMaxMb`, `containerLimitMb` (`not-in-a-container`, `unlimited` or MB), `javaVersion` |
| `runtime.jvm` | `runtime.memory_pressure` | WARN | `thresholdPercent`, `heapUsedMb`, `heapMaxMb`, `containerUsedMb` (working set), `containerLimitMb` |

MDC on every line: `requestId` (HTTP) and `transferId` (while screening).

## Formats

- Default: one readable line, `key="value"` pairs after the message.
- `--spring.profiles.active=json-logs`: Elastic Common Schema JSON, one object per line,
  MDC and key-value pairs as fields. Ready for Elasticsearch, Loki or Datadog.

## Not there yet

- JVM and HTTP metrics exist since ADR 0015 (Actuator, `/actuator/metrics`; Prometheus on
  port 8081 with the `kubernetes` profile). Business metrics do not: Micrometer counters by
  status and by `ground`, a timer around `LlmGateway.complete`, an alert on the share of
  `NOT_ASSESSED`. Nor do OpenTelemetry traces across request, worker and provider.
- Asynchronous appender: synchronous console logging costs about 20% of intake
  throughput (ADR 0012).
