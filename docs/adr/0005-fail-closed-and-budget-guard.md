# ADR 0005: The model drafts, the system decides

Status: Accepted (2026-11-11)

## Context

A model can return prose instead of JSON, an invented verdict, or a confident "clear" for
a transfer that policy says a person must see. Free and paid tiers both run out. None of
this may become a wrong movement of money or an unbounded bill.

## Decision

The model is never given the power to approve, reject or move money. Deterministic rules
sit around the call, in `domain` and `application`, and are tested without a model:

1. **Contract** (`AssessmentParser`): the answer must parse into `CLEAR` or `SUSPICIOUS`.
   Otherwise the transfer is held.
2. **Escalation** (`ScreeningPolicy`): a suspicious assessment, or any assessment at or
   above the review threshold, holds the transfer for a human.
3. **Budget** (`Budget`, `BudgetedLlm`): the requested tier is granted, downgraded to
   `FAST` from 80% of the monthly budget, or denied at 100%. Denied means held.
4. **No answer** (`ProviderChain`): if no provider answers, the transfer is held.
5. **Funds** (`Account.debit`): only the ledger can reject a transfer for lack of funds.

The states a transfer may reach from a model answer are `APPROVED` and `HELD`. `REJECTED`
and `SETTLED` are reached only by rules and people.

## Consequences

- The worst outcome of a model error is a human review, never a wrong payment.
- Spend has a ceiling that does not depend on any provider's dashboard.
- Cost: some transfers that were fine wait for a person. That is the intended trade.
