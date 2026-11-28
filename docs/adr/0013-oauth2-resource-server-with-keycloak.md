# ADR 0013: OAuth2 resource server; Keycloak is an adapter; tokens are validated locally

Status: Accepted (2026-11-11)

## Context

The API had no authentication: anyone could request a transfer from any account, read
any screening, release a held transfer under any name, or run settlement. A bank needs:

- **Authentication** that is standard (OAuth2 / OpenID Connect), with an identity provider
  the bank already runs or can replace.
- **Authorization** by role (customer, compliance analyst, operations) **and by ownership**
  (a customer acts only on accounts they own). Broken object-level authorization is the
  first risk in the OWASP API Security Top 10.
- **No added latency**: a call to the identity provider per request would put it on the hot
  path of every transfer.
- **The domain must not know the identity provider.**

## Decision

- The API is an **OAuth2 resource server** (Spring Security). Every request needs an
  `Authorization: Bearer` access token, except the OpenAPI contract and Swagger UI.
- Tokens are **validated locally**: RS256 signature against the issuer's keys (JWKS
  fetched once and cached), plus issuer, audience (`screened-transfers-api`), expiry
  (required, 30 s skew) and the principal claim. No introspection call per request.
  `alg: none`, foreign keys, foreign issuers and foreign audiences are refused.
- **Keycloak 26.8** is the identity provider of the demo (`java/keycloak/bank-realm.json`):
  realm `bank`, roles `customer`, `compliance_analyst`, `operations`, an audience mapper,
  5-minute access tokens, brute-force protection, PKCE S256. A local **dev issuer**
  (`demo/tokens.js`, key pair in `target/`) gives the same token shape without a
  container, for CI and offline demos. Production configures `security.issuer` and
  `security.jwk-set-uri`; the dev issuer is never trusted unless its public key is passed.
- **Where each piece lives** (the dependency rule again):

  | Layer | What it knows |
  |---|---|
  | `domain` | `Account.owner`: an account belongs to a customer. A banking fact, true with or without Keycloak. |
  | `application` | `Caller` (id + `Role` enum) and `Forbidden`. "Who asks" is an input of the use case. `AccountService.requireOwnedBy`, `findFor`, `canSee`. |
  | `infrastructure/security` | Spring Security, JWT, Keycloak's claim layout (`realm_access.roles`), the role-to-URL rules, 401/403 problem details. |

  Replacing Keycloak with Entra ID, Okta, Auth0 or Cognito changes `CallerTokenConverter`
  and `application.yml`. ArchUnit (ARC-1, ARC-2) proves the domain and the use cases import
  no security framework.
- **Two lines of authorization**: the role per URL in `SecurityConfiguration`; ownership in
  the use cases. A customer using someone else's account gets `403`; reading someone else's
  transfer or account answers `404`, so existence is not revealed.
- **The reviewer is the token**: release and reject record the authenticated analyst; any
  `reviewer` in the body is ignored. Idempotency keys are scoped per customer.
- If no issuer is configured, the application **refuses to start**. Fail closed, as with the
  model.

## Consequences

- Rules SEC-1..6 with tests: `SecurityHttpTest` (14 cases with real RS256 tokens signed by
  a test-only key), the Postman folder M, and `demo/live.sh attack` for the talk.
- Measured: local validation adds no network hop. Load figures with tokens are in
  `docs/evidence/`.
- The password grant is enabled **only** on the demo realm's `bank-cli` client so scripts
  can obtain tokens; people use Authorization Code + PKCE.
- Not done, and what a bank would add next, in order:
  1. **Sender-constrained tokens (DPoP or mTLS)**: a stolen token is useless without the
     client's key. Keycloak 26 supports DPoP; Spring Security supports DPoP-bound tokens.
     This is what FAPI 2.0 requires for payments.
  2. **Step-up authentication** for high amounts (`acr` claim, MFA/WebAuthn in Keycloak)
     before a transfer above the review threshold is accepted.
  3. **Four-eyes**: the analyst who releases cannot be the one who requested or approved
     the same case.
  4. Rate limiting per client and token revocation on logout (short lifetimes mitigate it).
  5. Customer identity as the bank's party id in a custom claim, not the login name.
