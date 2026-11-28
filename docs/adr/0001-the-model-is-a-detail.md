# ADR 0001: The model is a detail behind a port

Status: Accepted (2026-11-11)

## Context

Provider SDKs, model ids, prices and wire formats change several times a year. Business
rules about moving money do not. Code that mixes both changes for reasons the business
never asked for.

## Decision

Use cases depend on one interface, `LlmGateway`, expressed in domain terms: a request
carries a capability tier (`FAST`, `BALANCED`, `QUALITY`), a reply carries text, token
usage, provider and model. Providers implement it in `infrastructure`. Spring, Jackson and HTTP are
treated the same way: they are details, and `domain` and `application` do not import them.

## Consequences

- Use cases run in tests with a fake gateway: no network, no key, no cost.
- Replacing or adding a provider touches `infrastructure` and `application.yml` only.
- The port exposes only what the use cases need. Streaming or tool calling would be a
  new method or a new port, decided from a use case, not from a provider's feature list.
- Cost: one interface and one adapter per wire format. Paid once.

## Enforced by

ArchUnit rules ARC-1 and ARC-2 in `ArchitectureTest`.
