# ADR 0010: Business facts are journaled through a port; logs carry codes, never private data

Status: Accepted (2026-11-11)

## Context

A bank needs to answer, from the logs alone: what happened to transfer X, who decided,
which provider and prompt version were involved, what it cost, and why something was held.
It must answer that without the logs becoming a second, uncontrolled copy of customer data.

Two forces collide with the architecture:

- `application` may not depend on any framework (ARC-2). SLF4J is a framework.
- The model's rationale is free text written by a third party that received the holders'
  names. Anything it writes may contain personal data.

## Decision

- **Business facts go through ports**, one per module that owns them:
  `TransferJournal`, `ScreeningJournal`, `UsageJournal` (in `application`). The use case
  says `journal.received(transfer)`; it does not know how that is recorded.
- **SLF4J is the adapter** (`Slf4jTransferJournal`, ...), with the fluent API and key-value
  pairs. Logger names are stable categories: `journal.transfer`, `journal.screening`,
  `journal.usage` for facts; `llm.provider`, `http.access`, `worker.screening`,
  `batch.settlement` for technical signals.
- **Technical signals stay in infrastructure**: `ObservedProvider` decorates every provider
  and logs failures; `RequestCorrelationFilter` gives every request an `X-Request-Id`
  and one access line; `ProviderFactory` warns about unsupported providers at startup.
- **Codes, not prose**: the screening decision is logged as `decision`, `ground`
  (`ScreeningGround` enum, new in the domain), tier, provider, prompt version and clause
  ids. The reason text is never logged.
- **Privacy by construction**: accounts are masked to their last three characters
  (`PrivateData.account`); holder names, prompts and model text are never passed to a
  journal; free text from outside (provider errors, reviewer names) is flattened to one
  line, stripped of credentials and truncated (`PrivateData.freeText`).
- **Facts are journaled after they are stored**; a settlement chunk is journaled after its
  transaction commits, or as `settlement.chunk_rolled_back`.
- Format is configuration: readable `key="value"` lines by default; ECS JSON with the
  `json-logs` profile (Spring Boot structured logging), where MDC entries and key-value
  pairs become fields.

## Consequences

- Rules OBS-1..5 in the spec, with tests (`JournalTest`, `PrivateDataTest`,
  `Slf4j*JournalTest`, `ObservedProviderTest`, `ObservabilityHttpTest`). The HTTP test runs
  a whole transfer and asserts that no holder name, full account id, prompt or model
  sentence appears in the captured output.
- Use cases gained one constructor argument each. Checkstyle limits methods, not
  constructors, to four parameters.
- An audit store (a table, Kafka) is a second adapter of the same ports, not a rewrite.
- Not done: metrics and traces (Micrometer/OpenTelemetry), log sampling, an asynchronous
  appender for high volume. Redaction is pattern-based: it catches the credential formats
  we know, not every secret that could exist.
