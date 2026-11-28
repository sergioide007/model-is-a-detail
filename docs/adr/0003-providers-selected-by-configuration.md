# ADR 0003: Providers are strategies selected by configuration

Status: Accepted (2026-11-11)

## Context

The previous sample shipped an Anthropic adapter as commented-out code that had to be
uncommented to work. Code that changes by editing comments cannot be tested, reviewed
or switched at deploy time. The number of providers will grow.

## Decision

- **Strategy**: every provider implements `LlmProvider`. `application.yml` lists them
  under `llm.providers.<name>` with a `type`, an `enabled` flag, credentials, a
  tier-to-model map. `llm.chain` gives the order in which they are tried.
- **Template method**: `HttpChatProvider` owns what every HTTP provider shares (send,
  translate failures into "unavailable", measure latency). A subclass supplies only its
  authentication header, path, request body and how to read text and tokens from the reply. One subclass per wire format:
  OpenAI-compatible (NVIDIA, Ollama, LM Studio), Gemini, Anthropic.
- **Null object**: a provider that is disabled or has no credentials is built as
  `UnsupportedProvider`, which answers "unavailable" with the reason. The chain moves on;
  no caller checks flags.
- **Fakes** live in `llm.infrastructure.provider.fake` and are selected like any other
  provider (`type: fake`), with a `scenario`: `clear`, `suspicious`, `prose` or `down`.

## Consequences

- Adding a provider that speaks an existing wire format is a YAML entry.
- Adding a new wire format is one class with five short methods.
- No code is ever commented in or out; every provider class compiles and is tested.
- A misconfigured provider degrades to the next in the chain instead of failing startup.
  The reason is written into the stored screening case, so it is not silent.
