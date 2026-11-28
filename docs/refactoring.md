# When to refactor, and when not to

Refactoring changes structure without changing behaviour. It is justified by the next
change you need to make, not by taste.

## Refactor when

| Signal | Refactoring | Where it appears in this repo |
|---|---|---|
| A class changes for unrelated reasons (SDK upgrade, price change, business rule) | Extract interface, move the detail behind a port | `LlmGateway` and the providers |
| The same sequence with small variations is copied per vendor | Form template method | `HttpChatProvider` |
| `if (provider == ...)` or commented-out alternatives | Replace conditional with strategy | `LlmProvider` selected from YAML |
| `if (enabled)` / null checks at every call site | Introduce null object | `UnsupportedProvider` |
| A service reads another module's table | Move the rule next to its data, call the owner | `AccountService.move`, `BudgetedLlm` |
| Data and the rule about it live in different classes | Move method into the aggregate | `Account.debit`, `ScreeningPolicy.rule`, `Transfer` transitions |
| A method needs a comment to be understood | Extract method, name it after the comment | Enforced by Checkstyle; see `ScreenReceivedTransfers` |
| Behaviour hidden in a string constant | Extract to a versioned asset | `prompts/*.json` |
| A request waits on a slow or failing dependency | Split into record now, process later | `RequestTransfer` + `ScreeningWorker` |
| A loop that fetches, groups and commits by hand | Replace loop with a pipeline | `Gatherers.windowFixed` in `SettleApprovedTransfers` |

## Do not refactor when

- **There are no tests around the code.** Write a characterization test first; without
  it you are rewriting, not refactoring.
- **Nothing is about to change there.** Ugly, stable, rarely-read code costs nothing.
- **The abstraction would have one implementation and no test benefit.** A port earns
  its place when it buys a fake for tests or a second implementation. `LlmGateway` buys
  both; a `ClockPort` in this sample would buy neither beyond `java.time.Clock`.
- **You are in the middle of a behaviour change.** Finish or stash it. Mixed commits
  cannot be reviewed or reverted.
- **A release is hours away.** Structure changes carry risk with no user-visible gain;
  schedule them after.
- **A rewrite is cheaper.** A small module with wrong boundaries is replaced faster than
  it is reshaped.
- **The split only satisfies a metric.** Three one-line methods that must be read
  together are worse than one seven-line method.

## Order of work

1. Make the change easy (refactor, tests green before and after).
2. Make the easy change (behaviour, new test first).
3. Never both in the same commit.
