# ADR 0006: Ten-line methods and intention-revealing names, enforced in the build

Status: Accepted (2026-11-11)

## Context

The code is read on a projector by people who have never seen it. Comments that restate
the code drift from it; a method name is checked by every caller.

## Decision

- Checkstyle fails the build when a method body exceeds ten lines, a method takes more
  than four parameters, or cyclomatic complexity exceeds five. It also rejects unused
  and wildcard imports.
- Names carry the explanation: `downgradeWhenBudgetIsNearlySpent`, not `check`.
- Comments are reserved for what code cannot say: why a decision was taken, with a link
  to its ADR.
- SonarQube for IDE is the recommended editor companion; it is advisory, the build gate
  is Checkstyle.

## Consequences

- Long procedures become a sequence of named steps that reads like the spec.
- Cost: more small methods and some indirection. Where a split would hide a simple
  algorithm behind three hops, keep it together and stay under the limit another way,
  or record an explicit suppression with the reason.

## When this rule does not apply

Test sources are excluded from the limit.
See `docs/refactoring.md` for when to refactor and when to leave code alone.
