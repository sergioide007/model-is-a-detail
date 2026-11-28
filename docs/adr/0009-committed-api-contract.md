# ADR 0009: The API contract is a committed file that the build checks

Status: Accepted (2026-11-11)

## Context

An API described only in code drifts from its documentation the first time someone is in a hurry.
Consumers (the client team, a Postman collection, a reviewer) read the documentation, not the
controller. Writing the contract by hand first would be correct but doubles the work for a service
this size; generating it and never looking at it hides breaking changes.

## Decision

- springdoc generates OpenAPI 3.1 from the controllers, enriched with `@Tag`, `@Operation` and
  `@ApiResponse`. Problem details are declared once as shared components in `OpenApiConfiguration`.
- The generated contract is committed as `docs/api/openapi.json`. `ApiContractTest` starts the
  application, fetches `/v3/api-docs` and fails if it differs from the file, so a change to the API is
  always a visible diff in review. Regenerate with `-Dopenapi.update=true`.
- Swagger UI at `/swagger-ui.html` is the interactive documentation.
- The same scenarios are executable twice: from Postman for exploration, from `demo/e2e.sh` (newman)
  for repeatable runs. Each folder states the specification rules it proves.

## Consequences

- Reviewers see API changes as a JSON diff, separate from the code that caused them.
- The annotations live only in `infrastructure` controllers; `domain` and `application` stay free of them
  (ARC-1, ARC-2 keep it that way).
- Cost: controllers carry annotations, and the contract file must be regenerated when they change.
- Cost: the contract is derived from code, so it records what the code does, not what was agreed.
  When a consumer needs a contract-first process, invert the direction and generate the interfaces.
- The e2e scenarios for a misbehaving model use scripted fake providers selected by configuration
  (ADR 0003). They prove the rules, not the quality of any real model.
