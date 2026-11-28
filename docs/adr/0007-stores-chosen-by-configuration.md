# ADR 0007: Every store is a detail chosen by configuration

Status: Accepted (2026-11-11). Verified against real engines the same day (see the spec).

## Context

The data has four different shapes. Forcing all of it into one engine is a choice made
for the engine, not for the data. Hard-wiring four engines makes the sample impossible
to run on a laptop.

| Data                  | Shape                                 | Production store | Local default |
|-----------------------|---------------------------------------|------------------|---------------|
| Transfers, balances, spend | Rows, transactions, optimistic versions | PostgreSQL or MySQL | H2 in memory |
| Idempotency keys      | Key, value, time to live              | Redis            | In memory     |
| Screening cases       | Append-mostly documents, read by id   | MongoDB          | In memory     |
| Policy clauses        | Vectors searched by similarity        | pgvector         | In memory     |

## Decision

Each store sits behind a domain interface (`TransferRepository`, `IdempotencyStore`,
`ScreeningCaseRepository`, `PolicyIndex`, `Embedder`). The adapter is selected under
`storage.*` in `application.yml`; the relational engine by `spring.datasource`. Profiles
`postgres`, `mysql`, `redis` and `mongo` switch one store each. The SQL is the subset
that H2, PostgreSQL and MySQL share.

The default embedder hashes words into a vector. It needs no model and no network; it
matches vocabulary, not meaning. A semantic embedder (`OpenAiCompatibleEmbedder`, for
Ollama or any `/embeddings` endpoint) is selected with `storage.embedder`.

## Consequences

- `./mvnw spring-boot:run` works with nothing installed; the same jar runs on real stores.
- Use cases are tested with in-memory adapters in milliseconds.
- Cost: only the common SQL subset is used; engine-specific features (for example
  `SKIP LOCKED`) are given up in exchange for portability.
- Cost: four engines in production are four things to operate. Start with PostgreSQL
  alone (it can hold all four shapes) and add an engine when a measurement asks for it.
