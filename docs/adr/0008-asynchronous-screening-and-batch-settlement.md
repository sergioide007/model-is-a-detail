# ADR 0008: Screen asynchronously with a worker; settle in a batch

Status: Accepted (2026-11-11)

## Context

A model call takes from one to tens of seconds and can fail. A customer's request must
not wait for it, and must not be lost when it fails. Moving money is cheap, must be
atomic, and is traditionally done at a cut-off.

## Decision

- `POST /transfers` only records the transfer (`RECEIVED`) and answers `202`.
- A **worker** (`ScreeningWorker`, every second) runs `ScreenReceivedTransfers`: it reads
  the oldest received transfers, claims each one with an optimistic version update, and
  screens the claimed ones concurrently on virtual threads
  (`Gatherers.mapConcurrent`), bounded by `transfer.screening.concurrency`.
- A **batch** (`SettlementJob`, cron) runs `SettleApprovedTransfers`: it settles approved
  transfers in fixed-size chunks (`Gatherers.windowFixed`), one transaction per chunk.
- The transfers table is the queue. There is no broker.

## Consequences

- The request path has no dependency on any model provider.
- A second instance of the application can run the same worker safely: the version check
  lets only one of them claim a transfer.
- A chunk that fails rolls back alone and is retried on the next run.
- Cost: polling adds up to one second of delay and a query per tick. A broker is the
  next step when volume makes that query expensive, not before.
- Not handled: a worker process that dies after claiming leaves the transfer in
  `SCREENING`. A lease timeout would release it; see the spec's out-of-scope list.
