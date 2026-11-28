# Spec: bank transfers screened by a language model

Status: Implemented (2026-11-11). Every rule below maps to at least one test whose name
starts with the rule id (`trf2_...`, `scr1_...`, `ARC_3_...`).

## Purpose

A customer requests a transfer. A language model, given the bank's policy clauses,
drafts a risk assessment. The system decides: the model never approves, rejects or moves
money. The model is replaceable; the rules are not.

## Life of a transfer

```
POST /transfers            screening worker              settlement batch
     |                     (every second)                (23:00, or POST /settlements)
     v                           v                              v
  RECEIVED  ->  SCREENING  ->  APPROVED  ------------------>  SETTLED
                    |              ^                \
                    v              | human release    ->  REJECTED (no funds)
                  HELD  -----------+
                    \-- human reject --> REJECTED
```

## Modules and ownership

| Module      | Owns                                              | Public entry point                |
|-------------|---------------------------------------------------|-----------------------------------|
| `transfer`  | `Transfer` aggregate, idempotency keys, worker, batch | `RequestTransfer`, `TransferService`, `ScreenReceivedTransfers`, `SettleApprovedTransfers` |
| `account`   | `Account` balances                                | `AccountService`                  |
| `screening` | `ScreeningCase`, `ScreeningPolicy`, the agent     | `ScreeningService`                |
| `policy`    | Policy clauses and their vector index (RAG)       | `PolicyService`                   |
| `usage`     | LLM spend records and the monthly budget          | `SpendingService`, `BudgetedLlm`  |
| `prompt`    | Versioned prompt templates (JSON)                 | `PromptService`                   |
| `llm`       | The `LlmGateway` port and the providers           | `LlmGateway`                      |

A module's repository is private to that module. Other modules call its service.

## Layers inside a module

- `domain`: aggregates, value objects, policies, repository interfaces. JDK only.
- `application`: use cases and services. `domain` and `application` only. No Spring,
  no JSON, no HTTP, no SQL.
- `infrastructure`: controllers, JDBC/Redis/Mongo/pgvector adapters, HTTP providers,
  scheduled worker and batch, Spring configuration.

## Rules

### Transfer

- **TRF-1** A valid request is stored as `RECEIVED` and answered `202 Accepted`. It moves
  no money. Source and target must differ and exist; the amount must be positive.
- **TRF-2** A repeated `Idempotency-Key` returns the transfer created by the first request.
- **TRF-3** A transfer changes state only along the arrows above; anything else is a conflict.
- **TRF-4** The worker claims each `RECEIVED` transfer with an optimistic version check, so
  two workers never screen the same transfer. A screening that fails holds the transfer.
- **TRF-5** The batch settles `APPROVED` transfers in chunks; each chunk is one transaction
  that debits, credits and marks its transfers `SETTLED`, or does none of it.
- **TRF-6** A transfer without funds at settlement is `REJECTED` by rule, not by the model.
- **TRF-7** A `HELD` transfer leaves that state only when a named human releases or rejects it.

### Screening

- **SCR-1** Fail closed: an answer that breaks the output contract holds the transfer.
- **SCR-2** A transfer the model flags as suspicious is held for a human.
- **SCR-3** A clear assessment at or above the review threshold is still held.
- **SCR-4** If no provider answers, the transfer is held and the case is still stored.
- **SCR-5** The capability tier follows the amount (`FAST`, `BALANCED`, `QUALITY`).
  The use case never names a model.
- **SCR-6** Every case records the policy clauses given to the model, the prompt id and
  version, which provider answered, and its ground as a code (`CLEAR_ASSESSMENT`,
  `FLAGGED_BY_MODEL`, `REVIEW_THRESHOLD`, `NOT_ASSESSED`).

### Policy retrieval (RAG)

- **RAG-1** At startup every clause of `policies/transfer-policy.json` is embedded and indexed.
- **RAG-2** The model receives only the clauses nearest to the situation, not the whole policy.

### Usage

- **USE-1** Every answered LLM call is recorded with provider, model, tier, tokens and cost.
- **USE-2** Below 80% of the monthly budget, the requested tier is granted.
- **USE-3** From 80%, calls are downgraded to `FAST`.
- **USE-4** At 100%, no provider is called and the transfer is held.

### Prompt

- **PRM-1** Prompts live in `resources/prompts/<id>.json` with id, semantic version,
  system lines and user lines. No prompt text in Java.
- **PRM-3** A template with an unresolved placeholder fails at render time, not at the model.

(PRM-2 is covered by SCR-6.)

### LLM gateway

- **LLM-1** Providers are selected by configuration (`llm.chain`), not by code.
- **LLM-2** A provider that is disabled, undeclared or has no credentials is an
  `UnsupportedProvider` that reports why.
- **LLM-3** The chain tries providers in order and returns the first answer; every failure
  is reported with the provider name.
- **LLM-4** Model ids appear only in `application.yml`.

### Stores

- **STO-1** Each store is chosen in `application.yml` under `storage.*` and
  `spring.datasource`. Relational: H2, PostgreSQL or MySQL. Idempotency keys: memory or
  Redis. Screening cases: memory or MongoDB. Policy index: memory or pgvector.
- **STO-2** The configured relational database gets the schema and its indexes at startup
  (`spring.sql.init`); the build checks it on H2.

### API contract

- **API-1** The OpenAPI contract is committed (`docs/api/openapi.json`) and the build fails when the
  running application produces a different one.
- **API-2** Every operation has a summary and exactly one tag; failures are problem details.
- **API-3** The scenarios of this spec run end to end against the real HTTP interface
  (`docs/api/postman/`, `java/demo/e2e.sh`); each scenario states the rule ids it proves.
- **API-4** Swagger UI walks the API as numbered steps, in order, from
  `openapi/walkthrough.json`. Every operation belongs to one step and ends with **Try it**
  (who to authorize as, what to send, what to expect); a step naming an unknown route fails.

### Runtime and deployment (ADR 0015)

- **RUN-1** `GET /runtime/memory` (role `operations`) reports heap and non-heap, the processors
  and memory the JVM detected, and, inside a container, the cgroup working set and limit.
  Outside a container the container figures are null.
- **RUN-2** At startup `runtime.started` logs processors, memory, heap maximum and container
  limit.
- **RUN-3** When the heap or the container working set passes `runtime.pressure-threshold` of
  its limit, `runtime.memory_pressure` is logged at `WARN`.
- **RUN-4** `/actuator/health`, liveness and readiness answer without a token; the other
  actuator endpoints need `operations`.
- **RUN-5** With the `kubernetes` profile no state that another pod needs lives in one pod's
  memory, settlement is not scheduled in the pods, and probes and metrics are served on the
  management port 8081.

### Observability (ADR 0010)

- **OBS-1** Every business fact is journaled after it is stored: received, received again,
  screened, screening failure, settlement outcome (after the chunk commits) or rollback,
  human review, screening decision, model charge, budget downgrade or denial. Use cases
  emit them through ports (`TransferJournal`, `ScreeningJournal`, `UsageJournal`).
- **OBS-2** No log line contains a holder name, a full account id, a prompt, text written by
  the model or a credential. Accounts show their last three characters; free text from
  outside is flattened to one line, stripped of credentials and truncated.
- **OBS-3** Every HTTP response carries `X-Request-Id`: a well-formed incoming id is kept,
  anything else is replaced. Lines logged while serving a request carry it; lines logged
  while a transfer is screened carry its `transferId`.
- **OBS-4** A screening decision is logged as codes (decision, ground, tier, provider,
  prompt version, clause ids), never as the model's rationale.
- **OBS-5** Fail-closed paths log at `WARN` or `ERROR`: provider failure or unsupported
  provider, not assessed, budget downgrade or denial, screening crash, settlement rollback.

### Security (ADR 0013)

- **SEC-1** Every endpoint except the OpenAPI contract and Swagger UI requires an OAuth2
  bearer token signed by the configured issuer, for audience `screened-transfers-api`, not
  expired. Anything else is `401` with `WWW-Authenticate: Bearer` and a problem detail.
- **SEC-2** Roles: `customer` requests transfers and reads their own; `compliance_analyst`
  reads any transfer, screenings and policies and releases or rejects; `operations` runs
  settlement and reads spend. Any other combination is `403`.
- **SEC-3** A customer requests transfers only from accounts they own (`403` otherwise) and
  sees only their own transfers and accounts (`404` otherwise, to not reveal existence).
- **SEC-4** The reviewer recorded on release or reject is the authenticated analyst.
- **SEC-5** Idempotency keys are scoped per customer.
- **SEC-6** The API contract is public; without a configured issuer the application does
  not start.

### Following a transfer (ADR 0014)

- **STR-1** `GET /transfers/{id}/events` streams the transfer as Server-Sent Events: the
  current status first, then each change once and in order; the stream ends by itself at
  a final status (`REJECTED`, `SETTLED`) or after `transfer.follow.max-duration`.
- **STR-2** `GET /transfers/{id}/decision` answers once, as soon as the transfer leaves
  `RECEIVED` and `SCREENING`, or with its current status when the wait expires; no caller
  waits longer than `transfer.follow.max-wait`.
- **STR-3** Both check token, role and ownership like `GET /transfers/{id}` (SEC-1..3),
  before any event is sent.
- **STR-4** Changes are pushed when they are journaled; a change that was never pushed
  reaches the follower through reconciliation (`transfer.follow.reconcile-every`), and a
  late read never moves a status back (version filter).
- **STR-5** With `storage.transfer-feed=redis`, a change made by one instance reaches the
  followers connected to another; each instance holds one subscription.

### Architecture (enforced in the build)

- **ARC-1** `domain` depends on nothing outside `domain` and the JDK.
- **ARC-2** `application` depends on nothing outside `domain`, `application` and the JDK.
- **ARC-3** A `*Repository` is referenced only from its own module.
- **ARC-4** Controllers reference services and use cases, never repositories or the LLM module.
- **ARC-5** Only the `llm` module references provider classes.
- **ARC-6** Modules have no dependency cycles.
- **ARC-7** No method exceeds ten lines, four parameters or a cyclomatic complexity of
  five (Checkstyle, `config/checkstyle.xml`).

## HTTP interface

Every row needs a bearer token (SEC-1); 401 and 403 apply to all of them.

| Method | Path                         | Result                                          |
|--------|------------------------------|-------------------------------------------------|
| POST   | `/transfers`                 | 202 with the transfer; needs `Idempotency-Key`  |
| GET    | `/transfers/{id}`            | 200, or 404 as a problem detail                 |
| GET    | `/transfers/{id}/events`     | 200 `text/event-stream`, one event per status   |
| GET    | `/transfers/{id}/decision`   | 200 when decided or when `waitSeconds` expires  |
| POST   | `/transfers/{id}/release`    | 200, or 409 if the transfer is not `HELD`       |
| POST   | `/transfers/{id}/reject`     | 200, or 409 if the transfer is not `HELD`       |
| POST   | `/settlements`               | 200 with the number of transfers processed      |
| GET    | `/screenings/{transferId}`   | 200 with the screening case                     |
| GET    | `/policies/search?situation=`| 200 with the nearest policy clauses             |
| GET    | `/accounts/{id}`             | 200 with holder and balance                     |
| GET    | `/usage/summary`             | 200 with month spend, budget and call count     |
| GET    | `/runtime/memory`            | 200 with heap, non-heap and container memory    |
| GET    | `/runtime/memory/stream`     | 200 `text/event-stream`, one reading per second |

Without a token: `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`.

## Verified, and not

Verified on 2026-11-11 on one Windows machine with Docker Desktop:

- The build: Checkstyle, 77 tests (unit, ArchUnit, contract, HTTP on H2), including the
  three container tests against real Redis 7, MongoDB 7 and PostgreSQL 17 with pgvector.
- The logs of the six e2e scenarios: business facts present, no holder name or full account
  id in any of them (`docs/evidence/`).
- Intake under load on one laptop: about 3,000 requests per second (ADR 0012). Not a
  production figure.
- The running application end to end on real stores: PostgreSQL + Redis + MongoDB +
  pgvector (rows, idempotency keys, case documents and the seven indexed clauses
  checked directly in each engine), and separately on MySQL 8.4.
- Real providers, one transfer each: NVIDIA NIM, Gemini (`gemini-3.5-flash-lite`),
  Ollama (`llama3.2:3b`), and the chain `anthropic,gemini` where Anthropic has no key and
  becomes an `UnsupportedProvider`.

Verified on 2026-11-15 (ADR 0015, `docs/evidence/2026-11-15/`):

- The image (`java/Dockerfile`) with 768 MB and 256 MB limits and no swap: what the JVM
  detects, working set idle and under load, and the 256 MB container OOMKilled with the heap
  at 35% after `runtime.memory_pressure`.
- `docker compose --profile app`: the image with the `kubernetes` profile on PostgreSQL,
  Redis, MongoDB and Keycloak; a transfer requested, screened, released and settled; schema
  and indexes created in PostgreSQL.
- The image with a read-only root filesystem; probes and Prometheus on port 8081 only.
- The `settlement-job` client-credentials token from Keycloak, accepted by `POST /settlements`.

Not verified:

- Anthropic against the real service (no key). Its wire format is tested against a mock
  HTTP server.
- The `BALANCED` and `QUALITY` Gemini models (`gemini-3.5-flash`, `gemini-3.1-pro-preview`)
  were taken from the catalogue and never called; the preview model may have no free tier.
- The semantic embedder (`OpenAiCompatibleEmbedder`); the default hashing embedder matches
  vocabulary, not meaning.
- Behaviour under load on production-like infrastructure, and a worker that dies
  mid-screening (see below).
- The Kubernetes manifests (`java/k8s/`) on a cluster: they were rendered, not applied.
  Graceful shutdown of a pod holding a screening was configured, not observed.

## Out of scope

Sender-constrained tokens (DPoP/mTLS), step-up authentication and four-eyes review (ADR
0013), multi-currency conversion, recovery of a transfer left
in `SCREENING` by a worker process that died (a lease timeout would release it), tool
calling by the model, and evaluation of model quality. The fake provider proves policy;
evaluating real models is a separate activity outside the build.
