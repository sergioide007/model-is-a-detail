# PDR 0001: Prompt `transfer-screening` 1.0.0

Status: Accepted (2026-11-11)

A prompt decision record states why a prompt says what it says, so a later change is a
decision and not an accident. The prompt itself is `java/src/main/resources/prompts/transfer-screening.json`.

## Decisions

| Line in the prompt | Why |
|---|---|
| "You never approve, reject or move money" | States the limit the code enforces anyway (ADR 0005). The model is told its role so its wording matches it. |
| "Use only the policy clauses provided" | The clauses are retrieved per situation (RAG-2). An answer from the model's own idea of banking rules cannot be audited. |
| "If they do not cover the situation, answer SUSPICIOUS" | Unknown means a person looks. The safe default is in the prompt and again in the parser. |
| One JSON object with `verdict` and `rationale` | Two values are all the policy needs. A closed set of verdicts can be validated; free text cannot. |
| "citing the clause ids you used" | Makes the rationale checkable against the clause ids stored in the case (SCR-6). |
| Temperature 0, at most 300 answer tokens | Set in the provider template, not in the prompt: repeatable answers and a bounded cost per call. |

## What the prompt does not contain

Customer document numbers, addresses or balances. The situation carries names, amount
and a count of earlier transfers, nothing else (clause POL-07).

## Known limits

- Written and checked against one model (`meta/llama-3.2-90b-vision-instruct` on NVIDIA
  NIM, one live run). Other models may need a variant file.
- No evaluation set yet. Before changing this prompt, collect labelled situations and
  compare versions on them; bump the version on every change.
