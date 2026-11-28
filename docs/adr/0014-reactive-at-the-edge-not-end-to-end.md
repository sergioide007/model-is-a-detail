# ADR 0014: Reactive (Flux and Mono) at the delivery edge, not end to end

Status: Accepted (2026-11-12)

## Context

A customer who requests a transfer gets `202` and then has to poll `GET /transfers/{id}`
until the screening worker decides. Every poll is a full request: token validation, a
database read, a response, mostly to learn that nothing changed. Mobile and web clients
want to be told when the status changes.

Project Reactor (`Flux`, `Mono`) models exactly that: a `Mono` is one value that arrives
later; a `Flux` is a sequence of values over time, with backpressure. The question is
**where** it belongs in this architecture.

The rest of the system is blocking on purpose: JDBC, the MongoDB sync driver, the Redis
template and the provider `RestClient` are blocking, and Java 25 virtual threads make
blocking cheap (ADR 0008). Going reactive end to end (WebFlux, R2DBC, reactive drivers,
`Mono` in every port) would:

- put a framework type (`Mono`, `Flux`) in `application` and `domain`, breaking ARC-1 and
  ARC-2 and the thesis of this repository: the delivery mechanism is a detail;
- replace JDBC transactions and optimistic claims (TRF-4, TRF-5) with R2DBC equivalents
  for no measured gain: the bottleneck is the model call, not threads (ADR 0012);
- make every stack trace, test and log correlation (MDC) harder, for a team that writes
  ten-line imperative use cases.

## Decision

- Reactor lives **only in infrastructure**, in the transfer module's delivery adapter:
  `TransferTimeline` composes `Flux`/`Mono` on top of the existing, blocking
  `TransferService.findFor` (which still enforces ownership, SEC-3).
- `GET /transfers/{id}/events` returns `Flux<ServerSentEvent<TransferResponse>>`
  (`text/event-stream`): the current status first, then one event per change
  (`distinctUntilChanged`), ending by itself at a final status (`takeUntil`) or after
  `transfer.follow.max-duration` (`take`). Final means "no allowed next status", read
  from the domain's own transition table, not repeated.
- `GET /transfers/{id}/decision?waitSeconds=` returns `Mono<TransferResponse>`: one answer
  as soon as screening decides, or the current status when the wait (capped by
  `transfer.follow.max-wait`) expires. A long poll in one line:
  `follow(...).take(wait).takeUntil(decided).last()`.
- Changes are **pushed**, not polled. `PublishingTransferJournal` decorates the
  `TransferJournal` port: every transition already journaled after commit (received,
  screened, reviewed, settled) is also published to a `TransferFeed`, chosen by
  `storage.transfer-feed`:
  - `memory`: `LocalTransferFeed`, one `Sinks.many().multicast().directBestEffort()`;
    publishing is serialized (Reactive Streams rule 1.3; 10 000 concurrent followers
    in `LocalTransferFeedTest` caught the violation).
  - `redis`: `RedisTransferFeed` publishes only the transfer id on the channel
    `transfers.status-changed`; each instance holds **one** subscription, reads the
    transfer once if it has followers, and fans it out through its local sink. A change
    made on instance A reaches followers on instance B.
- A stream merges three sources: the current transfer (emitted synchronously, so the
  response is committed on the request thread), the feed, and a **slow reconciliation**
  read (`transfer.follow.reconcile-every`, 15 s), because Redis pub/sub is at-most-once.
  A version filter drops anything not newer than what the client already saw, so a late
  read can never move a status back.
- Blocking reads run on `Schedulers.boundedElastic()` (`Mono.fromCallable(...).subscribeOn`),
  never on Reactor's parallel threads; reconciliation ticks are `concatMap`ped and dropped
  under backpressure.
- Spring MVC serves both return types (Reactor on the classpath, async request timeout
  `spring.mvc.async.request-timeout: 3m`). Ownership and the token are checked before the
  stream starts, so a foreign transfer is a plain `404`, never a stream that fails.
  Async re-dispatch is permitted in `SecurityConfiguration` because the request was
  already authorized on its first dispatch.

## Consequences

- The domain and the use cases did not change. ArchUnit (ARC-1, ARC-2) still passes:
  `Flux` and `Mono` are a delivery detail, like JSON and HTTP.
- `StepVerifier` (reactor-test) tests the stream logic in milliseconds (STR-1..3); an HTTP
  test reads a real SSE stream end to end.
- Measured on a laptop (evidence `8-reactive.txt`): 5 000 followers, 5 000/5 000 events
  delivered, p99 156 ms in memory and 240 ms through Redis; 10 000 followers through
  Redis, 10 000/10 000, p99 230 ms, no errors. For 10 000 followers, polling every 250 ms
  meant about 40 000 database reads per second; push plus reconciliation, about 670.
- Each open stream holds a connection, not a thread. Tomcat refuses beyond
  `server.tomcat.max-connections` (default 8 192, now 20 000); `transfer.follow.max-duration`
  closes every stream eventually. Past one machine, the limit is connections per instance:
  scale out behind the load balancer, which the Redis feed already supports.
- The single local sink filters every change for every follower (O(followers) per change).
  That is cheap at these numbers; a per-transfer index of sinks is the next step if it
  shows up in a profile.
- The first emission must happen on the request thread: emitting it from another thread
  raced with Tomcat committing the headers (2 broken connections in 5 000 in the first run).
- Rejected: WebFlux plus R2DBC end to end (reasons above); WebSockets (two-way, harder to
  secure and proxy; SSE is plain HTTP and carries the same bearer token).
