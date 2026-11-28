# ADR 0011: Coding agents may change this code only behind guardrails a human controls

Status: Accepted (2026-11-11)

## Context

Coding agents write a growing share of the code. They are fast, and they are confident
when wrong. The risk is not a syntax error, which the build catches; it is a plausible
change to a business rule (a threshold, a state transition, the fail-closed contract) that
nobody asked for, made together with a matching change to its test.

"Trust the agent" and "forbid agents" are both wrong. The question is: how do we know an
agent did not change what we consider the core of the business, and who tells us?

## Decision

The core is named, not implied. It is:

- every `*/domain/*` package (aggregates, policies, value objects, enums);
- `resources/prompts/*.json` and `resources/policies/*.json`;
- the rules that guard the structure: `config/checkstyle.xml`, `ArchitectureTest`,
  `ApiContractTest`, `docs/api/openapi.json`;
- the spec and the decision records: `docs/spec/`, `docs/adr/`, `docs/pdr/`.

Five independent layers, each catching what the previous one lets through:

| Layer | When | Who tells us | Bypassable? |
|---|---|---|---|
| Claude Code `PreToolUse` hook (`.claude/hooks/protect-core.js`) | At the moment the agent edits a core file | The developer is asked to approve | Yes, locally (shell edits, other tools) |
| Tests named after rule ids (`trf6_...`, `obs2_...`) | Build | CI, red | Only by changing the test too |
| `CODEOWNERS` on core paths + branch protection | Pull request | GitHub requests the owner's review | No, server side |
| Pull request template: "core touched? which rule ids?" | Pull request | The author, then the reviewer | Social, not technical |
| Architecture, style and contract tests | Build | CI, red | Only by changing them, which is core |

A change to a rule and to its test in the same pull request is the signal reviewers look
for; `CODEOWNERS` makes that review mandatory.

## Consequences

- Agents work freely on infrastructure, adapters, tests of new behaviour and docs; they
  stop and ask on core files.
- The hook is a convenience, not a control: it lives on the developer's machine. The
  controls are CI and `CODEOWNERS` with branch protection, which must be enabled on GitHub
  (it is not, today).
- Not done: mutation testing (PIT) to prove the rule tests would fail if a rule changed;
  a signed provenance of which commits an agent wrote.
