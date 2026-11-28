# ADR 0015: Stateless pods, memory measured against the container, settlement once per cluster

Status: Accepted (2026-11-15)

## Context

The application ran as one JVM on one laptop. The question "what happens in Docker, or on a
Kubernetes cluster with several replicas" has four concrete answers in this code base:

1. **Memory.** A container is killed by the kernel when its cgroup reaches the limit, not
   when the Java heap is full. The heap is only part of what the kernel charges: metaspace,
   code cache, thread stacks, direct buffers and the JVM itself live outside it.
2. **State in one pod's memory.** With the defaults, idempotency keys, the transfer feed,
   screening cases and the policy index live in the JVM. A second pod does not see them: a
   retried request lands on another pod and creates a second transfer; a follower connected
   to pod A never hears the decision taken by the worker in pod B.
3. **Jobs that run in every pod.** The screening worker and the settlement cron are
   `@Scheduled` in every replica.
4. **Pods die.** Rolling updates, drains and the autoscaler stop pods every day; the kernel
   kills a pod that exceeds its memory limit without warning.

## Decision

- **The image packages the tested jar** (`java/Dockerfile`), layered, as a non-root user, with
  the heap sized as a share of the container limit (`-XX:MaxRAMPercentage=70`), never a fixed
  `-Xmx`, and `-XX:+ExitOnOutOfMemoryError` so a broken JVM is restarted instead of answering
  health checks.
- **Memory is measured against the container.** A `runtime` module (same three layers as the
  others) reads heap and non-heap from the JVM and the cgroup working set and limit
  (`memory.current - inactive_file`, `memory.max`). `GET /runtime/memory` and its stream show
  it; `runtime.started` logs what the JVM detected; `runtime.memory_pressure` warns at 90%.
- **Every pod is stateless.** The `kubernetes` profile requires the shared stores: Redis for
  idempotency and the feed, MongoDB for cases, PostgreSQL (pgvector) for transfers and the
  policy index. Addresses and secrets come from the environment.
- **Settlement runs once per cluster.** The profile disables the cron in the pods
  (`transfer.settlement-cron: "-"`); a Kubernetes `CronJob` with `concurrencyPolicy: Forbid`
  calls `POST /settlements` as the confidential client `settlement-job` (role `operations`).
- **The screening worker stays in every pod.** Claims are optimistic (TRF-4): two pods never
  screen the same transfer; the loser skips it.
- **Probes and metrics on a management port** (8081) that the Service does not publish.
  Liveness and readiness are Spring's availability states, not the stores: a store that is
  down must not make Kubernetes restart every pod at once.
- **Shutdown is graceful.** `terminationGracePeriodSeconds: 60` and the scheduler awaits
  termination for 50 s, longer than the provider timeout (45 s), so a pod told to stop
  finishes the screening it holds.
- **Resources:** memory request equals limit (768 Mi); CPU request without limit; the
  autoscaler scales on CPU.

## Measured (2026-11-15, Docker Desktop on the same laptop, `docs/evidence/2026-11-15/`)

| Limit | JVM detected | Idle | Under `demo/load.sh 20 64` | Outcome |
|---|---|---|---|---|
| 768 MB, no swap, 2 CPUs | 2 CPUs, 768 MB, heap max 520 MB | heap 90 MB, working set 269 MB | heap ≤ 100 MB, working set 329 MB | stable |
| 256 MB, no swap, 2 CPUs | 2 CPUs, 256 MB, heap max 174 MB | heap 45 MB (26%), working set 221 MB (86%) | `runtime.memory_pressure` at 251 MB, then killed | **OOMKilled, exit 137, heap at 35%**, no `OutOfMemoryError` |

The working set is about three times the heap in use. Sizing a pod by the heap is how it
gets killed while every heap dashboard is green.

Intake in the container was about 270 req/s against about 3,000 on the bare laptop (ADR
0012). The difference was not analysed: 2 CPUs instead of 12, Docker Desktop's port
forwarding on Windows and console logs through `docker logs` all play a part. It is not a
cluster figure.

## Consequences

- Scaling out raises intake. It does not raise screening in proportion: every pod asks for
  the same oldest `RECEIVED` transfers and the losers retry, and all pods share the model
  provider's rate limit. `SELECT ... FOR UPDATE SKIP LOCKED` (PostgreSQL only) is the next
  step if screening must scale with pods.
- **A pod killed without warning leaves its transfers in `SCREENING`.** Graceful shutdown
  covers rolling updates; it does not cover OOMKilled or a lost node. On a cluster this stops
  being a theoretical limit. The fix is a lease: a `screening_started_at` column and a
  reclaim of transfers whose lease expired. Not implemented.
- Startup is not coordinated. `schema.sql` is idempotent (`IF NOT EXISTS`), but two pods that
  start together can both try to seed the same account; one fails, restarts and finds it.
  In production the schema belongs to a migration job (Flyway or Liquibase), not to each pod.
- Without a CPU limit the JVM sees every core of the node (12 on the laptop) and sizes GC
  threads and pools for them. Set `-XX:ActiveProcessorCount` if that matters.
- The Kubernetes manifests (`java/k8s/`) were rendered with `kubectl kustomize` and the image
  ran with a read-only root filesystem and the `kubernetes` profile; the client-credentials
  token of `settlement-job` was obtained from a real Keycloak and accepted by
  `POST /settlements`. **They were not applied to a cluster.**
