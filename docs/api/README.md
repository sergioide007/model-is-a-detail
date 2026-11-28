# API catalogue: screened transfers

Base URL `http://localhost:8080`. JSON in and out. OAuth2 bearer tokens (see Authentication).

| Artifact | Where |
|---|---|
| Interactive documentation (Swagger UI), walked as numbered steps | `/swagger-ui.html` on a running application |
| The walkthrough itself (steps, examples, Try it) | [`java/src/main/resources/openapi/walkthrough.json`](../../java/src/main/resources/openapi/walkthrough.json) |
| Machine-readable contract (OpenAPI 3.1) | `/v3/api-docs`, committed as [openapi.json](openapi.json) |
| Postman collection and environment | [postman/](postman/) |
| Behaviour and rule ids behind each endpoint | [../spec/transfer-screening.md](../spec/transfer-screening.md) |

## Walking the API in Swagger UI

The tags are the steps of the demo, in order (API-4). Each operation ends with **Try it**: who
to authorize as, what to send, what to expect and what to point at in the logs. `POST /transfers`
offers named examples (`act2-cleared`, `act3-review-threshold`, `no-funds`, `not-your-account`).

| Step | Authorize as | Operations |
|---|---|---|
| 1. Request a transfer | rosa | `POST /transfers`, `GET /transfers/{id}` |
| 2. Follow it | rosa or ana.torres | `GET /transfers/{id}/decision`, `GET /transfers/{id}/events` |
| 3. Why it was decided | ana.torres | `GET /screenings/{transferId}`, `GET /policies/search` |
| 4. A person decides | ana.torres | `POST /transfers/{id}/release`, `POST /transfers/{id}/reject` |
| 5. Move the money | ops | `GET /accounts/{id}`, `POST /settlements` |
| 6. What the model costs | ops | `GET /usage/summary` |
| 7. The machine | ops | `GET /runtime/memory`, `GET /runtime/memory/stream` |

`demo/live.sh token <user>` copies a token to the clipboard (one hour with the local issuer, five
minutes with Keycloak); paste it in **Authorize**. Swagger UI keeps it across reloads.
Adding an endpoint means adding it to a step: the contract test fails otherwise.

## Authentication

Every endpoint except `/v3/api-docs` and Swagger UI needs `Authorization: Bearer <access token>` (SEC-1..6, ADR 0013).

| Role (realm role in the token) | May call |
|---|---|
| `customer` | `POST /transfers` from accounts they own; `GET /transfers/{id}` and `GET /accounts/{id}` of their own |
| `compliance_analyst` | `GET /transfers/{id}`, `GET /accounts/{id}`, `GET /screenings/{id}`, `GET /policies/search`, `POST /transfers/{id}/release` and `/reject` |
| `operations` | `POST /settlements`, `GET /usage/summary`, `GET /accounts/{id}`, `GET /runtime/memory`, `/actuator/metrics` |
| none | `/v3/api-docs`, Swagger UI, `/actuator/health` (liveness, readiness) |

| Answer | When |
|---|---|
| `401` + `WWW-Authenticate: Bearer` | No token; malformed, expired, unsigned or tampered token; another issuer or audience |
| `403` | The role does not allow the operation, or the source account is not the caller's |
| `404` | The transfer or account exists but is not the caller's (existence is not revealed) |

A token from the demo Keycloak (`docker compose up -d keycloak`; users rosa, tornillo, luis, ana.torres, ops;
password `demo-password-<user>`):

```bash
curl -s -X POST http://localhost:8180/realms/bank/protocol/openid-connect/token \
  -d grant_type=password -d client_id=bank-cli -d username=rosa -d password=demo-password-rosa
```

Without Keycloak, the demo scripts mint equivalent tokens with a local key (`demo/tokens.js`). The Postman
collection uses `token_rosa`, `token_tornillo`, `token_luis`, `token_analyst` and `token_ops`; `demo/e2e.sh`
fills them. Folder M covers the refusals.

## Conventions

- **Asynchronous by design.** `POST /transfers` records the transfer and answers `202`. A worker
  screens it a moment later; poll `GET /transfers/{id}`. The model is never on the request path.
- **Idempotency.** `POST /transfers` requires an `Idempotency-Key` header. The same key returns the
  transfer created by the first request, so a client that timed out can retry safely.
- **Errors are problem details** (RFC 9457, `application/problem+json`) with `title`, `status`,
  `detail` and `instance`.
- **Money** is `{ "amount": 500.00, "currency": "PEN" }`.

## Life of a transfer

```
RECEIVED -> SCREENING -> APPROVED -> SETTLED
                |            ^   \-> REJECTED   (no funds at settlement)
                v            |
              HELD ----------+  (a named person releases)
                \-> REJECTED    (a named person rejects)
```

A language model can only influence the step `SCREENING -> APPROVED | HELD`. `REJECTED` and `SETTLED`
are reached only by rules (the ledger) and people.

## Endpoints

| Method | Path | Success | Errors | Step |
|---|---|---|---|---|
| POST | `/transfers` | 202 | 404, 422, 400 | 1 |
| GET | `/transfers/{id}` | 200 | 404 | 1 |
| GET | `/transfers/{id}/events` | 200 `text/event-stream` | 404 | 2 |
| GET | `/transfers/{id}/decision?waitSeconds=` | 200 | 404 | 2 |
| POST | `/transfers/{id}/release` | 200 | 404, 409 | 4 |
| POST | `/transfers/{id}/reject` | 200 | 404, 409 | 4 |
| POST | `/settlements` | 200 | | 5 |
| GET | `/screenings/{transferId}` | 200 | 404 | 3 |
| GET | `/policies/search?situation=` | 200 | 400 | 3 |
| GET | `/accounts/{id}` | 200 | 404 | 5 |
| GET | `/usage/summary` | 200 | | 6 |
| GET | `/runtime/memory` | 200 | | 7 |
| GET | `/runtime/memory/stream?seconds=` | 200 `text/event-stream` | | 7 |

### Request a transfer

```bash
curl -X POST localhost:8080/transfers -H "Authorization: Bearer $ROSA" -H "Content-Type: application/json" -H "Idempotency-Key: demo-1" \
     -d '{"sourceAccountId":"PE-001","targetAccountId":"PE-002","amount":500.00,"currency":"PEN"}'
```

```json
{ "id": "85ba85cf-4ae1-41f2-8096-0bd5777fac01",
  "order": { "sourceAccountId": "PE-001", "targetAccountId": "PE-002",
             "amount": { "amount": 500.00, "currency": "PEN" } },
  "status": "RECEIVED", "reason": "received" }
```

Headers: `Location: /transfers/{id}`. Rules: source and target must differ and exist, the amount must be
positive (TRF-1).

### Read the decision and why

```bash
curl -H "Authorization: Bearer $ANALYST" localhost:8080/screenings/85ba85cf-4ae1-41f2-8096-0bd5777fac01
```

```json
{ "transferId": "85ba85cf-4ae1-41f2-8096-0bd5777fac01", "decision": "CLEARED", "ground": "CLEAR_ASSESSMENT",
  "reason": "As per [POL-03], a single transfer of a low amount ... is consistent with usual activity.",
  "policyClauseIds": ["POL-04", "POL-03", "POL-01"],
  "promptReference": "transfer-screening@1.0.0", "answeredBy": "gemini",
  "decidedAt": "2026-11-12T01:37:16.543857800Z" }
```

`answeredBy` is `nobody` when no provider answered; the case is stored anyway (SCR-4, SCR-6).

### Follow a transfer live (Flux) or wait for its decision (Mono)

```bash
curl -N -H "Authorization: Bearer $ROSA" -H "Accept: text/event-stream" localhost:8080/transfers/{id}/events
# event:status
# data:{"id":"...","status":"HELD",...}
# event:status
# data:{"id":"...","status":"REJECTED",...}   <- the stream ends here

curl -H "Authorization: Bearer $ROSA" "localhost:8080/transfers/{id}/decision?waitSeconds=10"
# answers as soon as the transfer leaves RECEIVED and SCREENING, or with its current status after 10 s
```

The stream starts with the current status, sends each change once, and closes at REJECTED or SETTLED or after
`transfer.follow.max-duration` (2 min). Changes are pushed as they are committed (in memory or through Redis pub/sub). `waitSeconds` is capped by `transfer.follow.max-wait` (30 s). Both check
ownership first: a foreign transfer is `404` before any event (STR-1..3, ADR 0014).

### Settlement, release, usage

`$ROSA`, `$ANALYST` and `$OPS` hold access tokens of rosa, ana.torres and ops (see Authentication).

```bash
curl -X POST localhost:8080/settlements -H "Authorization: Bearer $OPS"           # {"transfersProcessed":1}
curl -X POST localhost:8080/transfers/{id}/release -H "Authorization: Bearer $ANALYST"   # reason: "released by ana.torres"
curl -H "Authorization: Bearer $OPS" localhost:8080/usage/summary                 # {"spentUsd":0.000132,"budgetUsd":20,"calls":2}
```

## Error catalogue

| Status | When | Example `detail` |
|---|---|---|
| 400 | Missing `Idempotency-Key` header or `situation` parameter | Spring's standard message |
| 404 | The transfer, account or screening does not exist, or a referenced account does not | `transfer nope not found` |
| 409 | The state does not allow it: releasing a transfer that is not `HELD`; a concurrent update lost the version check | `transfer 1d84... is APPROVED and cannot become APPROVED` |
| 422 | A business rule is broken: same source and target, amount not positive | `source and target accounts must differ` |

```json
{ "title": "Not Found", "status": 404,
  "detail": "transfer nope not found", "instance": "/transfers/nope" }
```

## Keeping the contract honest

`ApiContractTest` fetches `/v3/api-docs` from the running application and compares it with
`openapi.json`; it also requires a summary and exactly one tag on every operation. If a controller
changes and the file does not, the build fails. After an intended change:

```bash
cd java && ./mvnw test -Dtest=ApiContractTest -Dopenapi.update=true
```

Review the diff of `openapi.json` like any other code change.

## Running the scenarios

The [Postman collection](postman/screened-transfers.collection.json) has 59 requests in 12 folders. Import it
with the [environment](postman/screened-transfers.environment.json) into Postman, or run it from a terminal:

```bash
cd java
demo/e2e.sh                       # all scenarios with fake providers: no network, no cost, about 2 minutes
demo/e2e.sh --real gemini         # folders A and B against one real provider: ONE model call
```

| Folder | Scenario | Application setting it needs | Rules proven |
|---|---|---|---|
| A | Smoke: app, contract and Swagger UI answer | any | |
| B | Happy path: record, screen, clear, settle, balances | `llm.chain=fake` or a real provider | TRF-1, TRF-4, TRF-5, USE-1, SCR-6 |
| C | High amount waits for a person, who releases it | same | SCR-3, TRF-7, TRF-3 |
| D | Same `Idempotency-Key` returns the same transfer | any | TRF-2 |
| E | Insufficient funds is rejected by the ledger, not the model | same | TRF-6 |
| F | Validation and error responses | any | TRF-1, TRF-3 |
| G | Policy retrieval (RAG) | any | RAG-2 |
| H | Provider down: held, case still stored | `llm.chain=fake-down` | SCR-4 |
| I | Model flags it: held | `llm.chain=fake-suspicious` | SCR-2 |
| J | Model answers prose: held, never approved | `llm.chain=fake-prose` | SCR-1 |
| K | Budget spent: no provider is called | `usage.monthly-budget-usd=0` | USE-4 |
| L | First provider down, second answers | `llm.chain=fake-down,fake` | LLM-3 |

Folders H to L only pass with the setting in the table, because they prove what the system does when
the model misbehaves. Running one against a healthy provider fails on purpose.
