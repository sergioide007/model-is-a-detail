# ADR 0002: Modular monolith; a repository is private to its module

Status: Accepted (2026-11-11)

## Context

A transfer touches several kinds of state: transfers, account balances, screening cases,
spend records, policy clauses. If any service may read any table, every schema change is
a system-wide change and rules such as the budget or the balance check get re-implemented
wherever the data is read.

## Decision

One deployable, seven modules (`transfer`, `account`, `screening`, `policy`, `usage`,
`prompt`, `llm`). Each has `domain`, `application` and `infrastructure` packages. A
repository is used only by its own module. A module that needs another module's data
calls that module's service:

- `SettleApprovedTransfers` asks `AccountService` to move money; it never updates the
  accounts table.
- `ScreeningAgent` asks `BudgetedLlm` (module `usage`) for a completion; it never reads
  the spend table.
- `ScreenReceivedTransfers` passes the facts of a transfer to `ScreeningService`; the
  screening module never reads the transfers table.

Dependencies point one way: `transfer` -> `screening` -> `policy`, `prompt`, `usage` -> `llm`.

## Consequences

- Each rule exists once, next to the data it reads.
- Splitting a module into its own service later replaces an in-process call with a
  remote one; no rule moves.
- Cost: a service method is sometimes a thin pass-through to its repository. Accepted.

## Alternatives considered

- Layer-first packages (`controllers`, `services`, `repositories`): simple to read, but
  nothing stops a service from using a foreign repository.
- Microservices: the boundaries are the same; the operational cost is not justified here.

## Enforced by

ArchUnit rules ARC-3, ARC-4 and ARC-6 in `ArchitectureTest`.
