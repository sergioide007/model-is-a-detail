# ADR 0012: Capacity is measured, not claimed; intake and screening scale differently

Status: Accepted (2026-11-11)

## Context

"A bank transfer system must handle 20,000 TPS" is a common requirement. It hides two
different numbers:

- **Intake**: how many transfer requests per second the system can accept and store
  durably (`POST /transfers` → `202`).
- **Screening**: how many transfers per second get a risk assessment. Each one needs a
  model call that takes 0.5–15 s and is rate-limited by the provider.

These differ by orders of magnitude, and no architecture removes that gap.

## Measured (2026-11-11, one laptop, not a production environment)

Intel i7-10850H, 32 GB, Windows 11, one JVM (Java 25, virtual threads), H2 in memory,
in-memory idempotency, fake provider, the load generator (autocannon, 64 connections,
20 s, unique `Idempotency-Key` per request) on the same machine. Command: `demo/load.sh`.

| Run | Intake req/s | p50 | p99 | Socket errors |
|---|---|---|---|---|
| Logs as shipped (journal at `INFO`, synchronous console) | 2,955 | 85 ms | 368 ms | 1.0% |
| Journal and access logs at `WARN` | 3,666 | 79 ms | 209 ms | 1.0% |
| Logs as shipped, repeated by `demo/evidence.sh` (`docs/evidence/2026-11-11/6-load.txt`) | 3,531 | 72 ms | 156 ms | 1.0% |
| Screening during any run | ~14 transfers/s | | | |

Two runs of the same configuration differ by about 20% (2,955 and 3,531): a laptop is a
noisy instrument. A release gate needs several runs on dedicated machines, compared as a
range, never one number.

Readings:

- Synchronous console logging costs about 20% of intake throughput and almost doubles p99.
- Screening is capped by **configuration**, not hardware: `batch-size: 20` per poll,
  `screening-poll-interval: 1s` (fixed delay), `concurrency: 4`.
- The socket errors come from the load generator and server sharing one Windows host
  (ephemeral ports); they are not HTTP errors (non-2xx: 0).
- None of this says anything about PostgreSQL, Redis or the network.

## Decision

1. We publish measured numbers with the machine, the configuration and the command. We do
   not publish a TPS figure we have not measured on production-like infrastructure.
2. The **intake** path is the one that must scale to bank volumes. Its design: stateless
   instances behind a load balancer, idempotency in Redis (`SET NX` with TTL), one insert
   per request, no model on the path.
3. **Screening** is not a TPS problem but a **coverage** problem: decide which transfers
   need a model at all. Deterministic rules screen everything; the model screens what the
   rules cannot decide. At 20,000 TPS, even 1% to a model is 200 calls/s, a paid tier
   with a negotiated rate limit, never a free one.
4. The load test that gates a release is `perf/intake-load.yml` (Taurus, runs locally with
   `bzt` and on BlazeMeter unchanged) with pass/fail criteria: p99 < 250 ms and errors
   < 0.1%.

## Path to 20,000 TPS of intake (not built; each step justified by a measurement)

| Step | Removes | Expected effect |
|---|---|---|
| PostgreSQL + Redis profile, measured on servers, not a laptop | H2 and the shared host | The real per-instance number |
| Asynchronous log appender, JSON to stdout, shipping outside the JVM | 20% cost of logging | Back to the `WARN` numbers with full logs |
| N stateless instances (horizontal) | One JVM | Near-linear until the database is the limit |
| HikariCP pool sized to the database, not to threads | Virtual threads queueing on 10 connections | Stable p99 |
| Insert transfers in micro-batches, or append to Kafka and persist from consumers | One commit per request | The database stops being the ceiling |
| Partition transfers by source account (table partitioning or shards) | Single primary write path | Write scale-out |
| Replace polling with a broker or `LISTEN/NOTIFY` | Polling delay and query per tick | Screening starts in milliseconds |
| Settle with net movements per account per chunk | Hot-account version conflicts that roll back whole chunks | Settlement of popular accounts stops retrying |

## Risks we accept and how we contain them

| Risk | Containment today | Next |
|---|---|---|
| Model provider slow or down | Fail closed (held), fallback chain, timeout | Circuit breaker per provider |
| Model cost spike | Monthly budget guard (80% downgrade, 100% deny) | Per-hour rate limit |
| Duplicate transfer on retry | Idempotency key | Unique constraint on the key in the database |
| Worker dies mid-screening | None: transfer stays `SCREENING` | Lease timeout |
| Hot account at settlement | Chunk rolls back alone and retries next run | Net movements per chunk |
| Overload of intake | None | Rate limiting per client at the gateway, back-pressure (`429`) |
