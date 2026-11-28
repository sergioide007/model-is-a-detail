# ADR 0004: Prompts are versioned JSON assets

Status: Accepted (2026-11-11)

## Context

A prompt is behaviour, but it changes on a different rhythm and by different people than
Java code. Embedded in a string constant, it has no version, no owner and no history a
reviewer can read on its own.

## Decision

Each prompt is a file `resources/prompts/<id>.json` with `id`, `version` (semantic),
`system` and `user` as arrays of lines (placeholders as `{{name}}`). The `prompt` module loads and
renders them. A stored screening case records the prompt id and version that produced it.

## Consequences

- A prompt change is a readable diff of one JSON file plus a version bump.
- Any stored decision can be traced to the exact prompt text.
- Prompts are not portable across models. When a provider needs its own wording, add a
  variant file and select it in configuration; the use case does not change.
- Cost: one indirection to read a prompt. Rendering fails fast on a missing placeholder.

## Why JSON and not YAML or a database

JSON is strict about whitespace and quoting, which matters for prompt text, and needs no
extra parser. A database is the right home once non-developers edit prompts at runtime;
the `PromptCatalog` interface is where that swap happens.
