# model-is-a-detail

> **The model is a detail.**
> Clean Architecture applied to AI agents: resilient model-agnostic ports and clean agentic loops in **Java 25 + Spring Boot 4**.
> Companion code for **Código Sintético** and the talk **«El modelo es un detalle»** at [JConf Perú 2026](https://jconfperu.org).

[![Java](https://img.shields.io/badge/Java-25-orange?logo=openjdk)](https://openjdk.org/projects/jdk/25/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

🇬🇧 [English](#english) · 🇪🇸 [Español](#español) · [Architecture](#architecture--arquitectura) · [Development story](docs/DEVELOPMENT.md)

---

## Why this matters / Por qué importa esto

Every AI-backed system faces the same risk: coupling business rules to a provider.
When GPT-4 is deprecated, when Gemini changes its API, when you need to run on-prem —
systems that mixed SDK calls into their business logic break in ways that require rewrites.

**The port pattern solves this.** Provider, model id, wire format and SDK live in the
outer ring. The business rule — *«transfers above 10 000 PEN always need a human»* —
lives in the domain, with no mention of any vendor. Swapping providers is a one-line
config change. ArchUnit fails the build if that ever stops being true.

---

## Architecture / Arquitectura

### 1. The system in one picture / El sistema en una imagen

```mermaid
flowchart LR
    client([Customer app / Banca móvil]) -->|"POST /transfers + bearer token<br/>202 in ms"| api
    client -..->|"login: OAuth2 + PKCE"| kc[(Keycloak<br/>realm bank)]
    kc -..->|"public keys (JWKS), cached"| api
    reviewer([Compliance analyst / Analista]) -->|"release / reject"| api
    subgraph app["Java 25 · Spring Boot 4 · modular monolith"]
        api[HTTP API<br/>OpenAPI contract]
        worker[[Screening worker<br/>virtual threads]]
        batch[[Settlement batch<br/>chunks · 1 tx each]]
        rules{{"Deterministic rules<br/>decide"}}
    end
    api --> sql[(PostgreSQL / MySQL / H2<br/>transfers · accounts · llm_calls)]
    api --> redis[(Redis<br/>idempotency keys)]
    worker --> rules
    worker -->|"clauses nearest<br/>to the situation"| vec[(pgvector<br/>policy RAG)]
    worker -->|"draft assessment<br/>(never decides)"| chain["LLM chain from YAML<br/>gemini → nvidia → ollama → fake"]
    worker --> mongo[(MongoDB<br/>screening cases)]
    batch --> sql
    app -..->|"journal.* · codes, masked"| logs[(Logs: text or ECS JSON)]
```

### 2. Dependencies point inward / Las dependencias apuntan hacia adentro

Every module (`transfer`, `account`, `screening`, `policy`, `usage`, `prompt`, `llm`) has
the same three layers. ArchUnit fails the build if an arrow points the wrong way.

```mermaid
flowchart TB
    subgraph infra["infrastructure: Spring, JDBC, Redis, Mongo, HTTP, SLF4J"]
        ctrl[Controllers]
        adapters["Adapters<br/>JdbcTransferRepository · GeminiProvider<br/>Slf4jTransferJournal · RedisIdempotencyStore"]
        jobs[ScreeningWorker · SettlementJob]
    end
    subgraph appl["application: use cases and ports — no framework"]
        uc["RequestTransfer · ScreenReceivedTransfers<br/>SettleApprovedTransfers · ScreeningService<br/>ExecuteAgentLoopUseCaseImpl · ReviewCodeUseCase"]
        ports["Ports: LlmGateway · LlmPort · ToolExecutionPort<br/>CaseFactsRepositoryPort · TransferJournal<br/>ScreeningJournal · UsageJournal · UnitOfWork"]
        dto["Contracts: LlmRequest · LlmExecutionResult · LlmError"]
    end
    subgraph dom["domain: records, enums, policies — JDK only"]
        model["Transfer · Account · Money · ScreeningPolicy · Budget<br/>AgentSession · CaseFacts · Scratchpad<br/>StopReason · ToolCall · TaskTier"]
    end
    ctrl --> uc
    jobs --> uc
    adapters -. implements .-> ports
    adapters -. implements .-> model
    uc --> ports
    uc --> model
```

### 3. Life of a transfer / Vida de una transferencia

The model can only lead to `APPROVED` or `HELD`. `REJECTED` and `SETTLED` belong to rules,
the ledger and people.

```mermaid
stateDiagram-v2
    [*] --> RECEIVED: POST /transfers (202)
    RECEIVED --> SCREENING: worker claims (optimistic version)
    SCREENING --> APPROVED: CLEAR_ASSESSMENT below review threshold
    SCREENING --> HELD: FLAGGED_BY_MODEL · REVIEW_THRESHOLD · NOT_ASSESSED · crash
    HELD --> APPROVED: named human releases
    HELD --> REJECTED: named human rejects
    APPROVED --> SETTLED: batch moves the money
    APPROVED --> REJECTED: no funds at settlement (rule)
    SETTLED --> [*]
    REJECTED --> [*]
```

### 4. Agentic loop & screening, step by step / Bucle agéntico y evaluación, paso a paso

```mermaid
sequenceDiagram
    autonumber
    participant UC as ExecuteAgentLoopUseCaseImpl
    participant P as LlmPort (Anthropic / OpenAI / Ollama / Fake)
    participant T as ToolExecutionPort (MCP)
    participant F as CaseFacts & Scratchpad
    UC->>F: save CaseFacts (immutable business context)
    loop while StopReason == TOOL_USE
        UC->>P: execute(LlmRequest with CaseFacts + Scratchpad)
        alt LlmExecutionResult.Failure (TRANSIENT, isRetryable=true)
            P-->>UC: LlmError(TRANSIENT) → retry / Fallback Chain
        else LlmExecutionResult.Failure (isRetryable=false)
            P-->>UC: LlmError(VALIDATION / PERMISSION) → fail-closed
        else LlmExecutionResult.Success (StopReason.TOOL_USE)
            P-->>UC: ToolCall list
            UC->>T: executeTool(call)
            T-->>UC: tool output → append to Scratchpad
        else LlmExecutionResult.Success (StopReason.END_TURN / MAX_TOKENS)
            P-->>UC: final content + TokenUsage
        end
    end
```

### 5. Guardrails for coding agents & CI/CD / Guardarraíles para agentes de código y CI/CD

```mermaid
flowchart LR
    edit["Agent edits a file"] --> hook{"Core file?<br/>.claude/hooks/protect-core.js"}
    hook -->|yes| ask["A person approves<br/>or the edit stops"]
    hook -->|no| build
    ask --> build["./mvnw verify<br/>rule-id tests · ArchitectureTest · CoreIsCleanTest · Checkstyle · contract"]
    build --> pr["Pull request<br/>template: core? rules? agent?"]
    pr --> audit["CI/CD Headless Audit (claude -p)<br/>.claude/rules/architecture.md<br/>paths: **/domain/**, **/application/**"]
    audit --> owners{"CODEOWNERS<br/>owner review required"}
    owners --> merge([merge])
```

### Documentation map / Mapa de documentación

| What / Qué | Where / Dónde |
|---|---|
| **Full development story** / Historia completa del proyecto | [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) |
| Rules with ids / Reglas con id | [docs/spec/transfer-screening.md](docs/spec/transfer-screening.md) |
| Architecture decisions / Decisiones de arquitectura (0001–0015) | [docs/adr/](docs/adr/) |
| Product decisions / Decisiones de producto | [docs/product/decisions.md](docs/product/decisions.md) |
| Prompt decisions / Decisiones de prompt | [docs/pdr/](docs/pdr/) |
| Model evaluation / Evaluación de modelos | [docs/evaluation.md](docs/evaluation.md) |
| Team conventions / Convenciones del equipo | [docs/conventions.md](docs/conventions.md) |
| Logs and signals / Logs y señales | [docs/odd/signals.md](docs/odd/signals.md) |
| API catalogue and Postman / Catálogo de API y Postman | [docs/api/](docs/api/) |
| Evidence / Evidencias medidas | [docs/evidence/](docs/evidence/) |

---

## English

### The idea

Robert C. Martin's dependency rule: **dependencies point inward**. The business rule must
not depend on the database — or, in the agentic era, on the **model**. The provider, the
model id and the SDK live in the outer ring. The core imports a **port**, never `anthropic`
or `openai`. Switching providers becomes a configuration change, not a rewrite.

```mermaid
flowchart TB
    subgraph OUTER["🔌 Outer ring · adapters and frameworks · know the SDKs · chosen in application.yml"]
        direction LR
        drivers["<b>Drive the app</b><br/>TransferController<br/>ScreeningWorker · SettlementJob"]
        driven["<b>Driven by the app</b><br/>GeminiProvider · OpenAiCompatibleProvider · AnthropicProvider<br/>JdbcTransferRepository · RedisIdempotencyStore<br/>MongoScreeningCaseRepository · Slf4jTransferJournal"]
        subgraph APP["⚙️ Use cases · application · no Spring, no JSON, no HTTP, no SQL"]
            direction LR
            usecases["RequestTransfer · ScreenReceivedTransfers<br/>SettleApprovedTransfers · ScreeningService · BudgetedLlm"]
            ports(["<b>Ports</b><br/>LlmGateway · TransferJournal · UnitOfWork<br/>TransferRepository · IdempotencyStore"])
            subgraph CORE["💼 Domain · JDK only"]
                domain["Transfer · Account · Money<br/>ScreeningPolicy · Budget<br/>TransferStatus · ScreeningGround · TaskTier"]
            end
        end
    end
    drivers -- "calls" --> usecases
    usecases -- "depends on" --> ports
    usecases -- "applies the rules of" --> domain
    driven == "implements · dependency inversion" ==> ports
    ports -- "speak in" --> domain

    style OUTER fill:#fff4e5,stroke:#b26a00,color:#5c3700
    style APP fill:#e8f1fb,stroke:#1f5fa8,color:#0d3366
    style CORE fill:#e9f7ee,stroke:#2e7d4f,color:#12482a
    classDef box fill:#ffffff,stroke:#666,color:#1a1a1a
    class drivers,driven,usecases,ports,domain box
```

Every arrow points **inward**: nothing in the domain or use cases names Spring, a database
or a vendor. The bold arrow is the trick: `GeminiProvider` depends on the port, not the
other way round, so `llm.chain: gemini` → `llm.chain: ollama` is a configuration change.
ArchUnit fails the build if an arrow ever points outward (ARC-1, ARC-2, ARC-5).

### Quick start (no API key, no provider)

```bash
# Java — requires JDK 25 (Maven wrapper auto-downloads Maven)
cd java
./mvnw verify                    # Checkstyle + the whole suite: unit, arch, contract, security, reactive, HTTP
demo/run-app.sh                  # http://localhost:8080 — fake provider, local dev token issuer
demo/eval.sh fake,fake-suspicious,fake-prose,fake-down   # evaluation harness, no network (docs/evaluation.md)
```

### Try the full flow

```bash
# Terminal A — start the app
demo/run-app.sh fake             # or: gemini, nvidia, ollama, nvidia,ollama

# Terminal B — drive it (each command sends the right person's token)
demo/live.sh request 500        # rosa: POST /transfers → RECEIVED
demo/live.sh watch              # poll until APPROVED or HELD
demo/live.sh stream             # SSE: live status changes (Flux)
demo/live.sh decision           # long-poll: one answer when screening decides (Mono)
demo/live.sh why                # analyst: policy clauses, prompt version, provider used
demo/live.sh settle             # operations: run the settlement batch now
demo/live.sh usage              # operations: LLM spend vs monthly budget
demo/live.sh attack             # six requests the API must refuse: 401 · 401 · 401 · 403 · 404 · 403
```

```bash
# End-to-end (no network, ~95 s)
demo/e2e.sh
# One real model call
demo/e2e.sh --real gemini
# Load test: ~3 000 req/s intake on a laptop (ADR 0012)
demo/load.sh 20 64
```

### Layout

```
java/        Java 25 + Spring Boot 4: bank transfers screened by a model.
             Seven modules (transfer, account, screening, policy, usage, prompt, llm),
             each with domain · application · infrastructure.
             See docs/spec/transfer-screening.md
docs/        Spec, ADRs, prompt decisions, product decisions, observability, API, evidence
```

### Three dividends (Martin, 2017) & Java 25

- **Testability** — the use case runs against `FakeLlmAdapter` / `FakeLlmPort`: no network, no cost, in milliseconds.
- **Provider & paradigm independence** — routing `QUALITY` to one provider and `FAST` to another lives in config; swapping generative LLMs or non-autoregressive models (e.g., JEV/JEPA) only adds an adapter.
- **Readable policy** — an auditor reads the use case and sees the business rule, not SDK detail.
- **Java 25 expressiveness** — `record` & `sealed interface` (`LlmExecutionResult`), pattern matching in `switch`, and Virtual Threads (Project Loom) for high-concurrency I/O-bound agentic loops.

### What the build enforces

- **Architecture** (`ArchitectureTest`, ArchUnit): `domain` and `application` import neither
  Spring nor JSON nor HTTP; a repository is used only by its own module; only the `llm`
  module knows a vendor; modules have no cycles.
- **Style** (`config/checkstyle.xml`): no method over ten lines, four parameters or a
  cyclomatic complexity of five.
- **Configuration, not code**: providers (`llm.chain`, `llm.providers.*`), model ids,
  prices, thresholds and stores (`storage.*`) live in `application.yml`. A provider that
  is disabled or has no key becomes an `UnsupportedProvider`; nothing is commented out.
- **Prompts and policies as data**: `resources/prompts/*.json`, `resources/policies/*.json`.
- **Committed API contract**: `docs/api/openapi.json` — the build fails if it drifts from code.

### Stores are details too

H2 and in-memory adapters by default. Full stack with Docker:

```bash
docker compose up -d
demo/run-app.sh fake --spring.profiles.active=postgres,redis,mongo
```

Container tests are skipped automatically when Docker is not running.

### Security

Every endpoint requires an OAuth2 bearer token (Keycloak realm `bank`, or the local
dev issuer the demo scripts use). Tokens are validated locally — no call to Keycloak per
request. Roles: `customer`, `compliance_analyst`, `operations`. A customer acts only on
accounts they own. See [ADR 0013](docs/adr/0013-oauth2-resource-server-with-keycloak.md).

```bash
docker compose up -d keycloak
ISSUER=keycloak demo/run-app.sh
```

### Reactive edge

`GET /transfers/{id}/events` → `Flux` as Server-Sent Events.
`GET /transfers/{id}/decision` → `Mono` (long-poll until screening decides).

10 000 followers measured, p99 230 ms. Project Reactor lives **only in** the delivery
adapter (`TransferTimeline`); the domain and use cases stay imperative on virtual threads.
See [ADR 0014](docs/adr/0014-reactive-at-the-edge-not-end-to-end.md).

---

## Español

### La idea

La regla de dependencia de Robert C. Martin: **las dependencias apuntan hacia adentro**.
Las reglas de negocio no deben depender de la base de datos —ni, en la era agéntica, del
**modelo**—. El proveedor, el id del modelo y el SDK viven en el anillo exterior. El
núcleo importa un **puerto**, nunca `anthropic` ni `openai`. Cambiar de proveedor pasa a
ser un cambio de configuración, no una reescritura.

```mermaid
flowchart TB
    subgraph OUTER["🔌 Anillo exterior · adaptadores y frameworks · conocen los SDK · se eligen en application.yml"]
        direction LR
        drivers["<b>Mueven la aplicación</b><br/>TransferController<br/>ScreeningWorker · SettlementJob"]
        driven["<b>Los usa la aplicación</b><br/>GeminiProvider · OpenAiCompatibleProvider · AnthropicProvider<br/>JdbcTransferRepository · RedisIdempotencyStore<br/>MongoScreeningCaseRepository · Slf4jTransferJournal"]
        subgraph APP["⚙️ Casos de uso · application · sin Spring, JSON, HTTP ni SQL"]
            direction LR
            usecases["RequestTransfer · ScreenReceivedTransfers<br/>SettleApprovedTransfers · ScreeningService · BudgetedLlm"]
            ports(["<b>Puertos</b><br/>LlmGateway · TransferJournal · UnitOfWork<br/>TransferRepository · IdempotencyStore"])
            subgraph CORE["💼 Dominio · solo el JDK"]
                domain["Transfer · Account · Money<br/>ScreeningPolicy · Budget<br/>TransferStatus · ScreeningGround · TaskTier"]
            end
        end
    end
    drivers -- "llama a" --> usecases
    usecases -- "depende de" --> ports
    usecases -- "aplica las reglas de" --> domain
    driven == "implementa · inversión de dependencias" ==> ports
    ports -- "hablan en términos de" --> domain

    style OUTER fill:#fff4e5,stroke:#b26a00,color:#5c3700
    style APP fill:#e8f1fb,stroke:#1f5fa8,color:#0d3366
    style CORE fill:#e9f7ee,stroke:#2e7d4f,color:#12482a
    classDef box fill:#ffffff,stroke:#666,color:#1a1a1a
    class drivers,driven,usecases,ports,domain box
```

Todas las flechas apuntan **hacia adentro**: nada en el dominio ni en los casos de uso
nombra a Spring, a una base de datos o a un proveedor. La flecha gruesa es el truco:
`GeminiProvider` depende del puerto y no al revés, por eso pasar de `llm.chain: gemini`
a `llm.chain: ollama` es configuración. ArchUnit rompe el build si alguna flecha apunta
hacia afuera (ARC-1, ARC-2, ARC-5).

### Inicio rápido (sin clave de API, sin proveedor)

```bash
# Java — requiere JDK 25 (el wrapper descarga Maven)
cd java
./mvnw verify                    # Checkstyle + toda la suite: unidad, arquitectura, contrato, seguridad, reactivas, HTTP
demo/run-app.sh                  # http://localhost:8080 — proveedor fake, emisor de tokens local
demo/eval.sh fake,fake-suspicious,fake-prose,fake-down   # harness de evaluación, sin red (docs/evaluation.md)
```

### Prueba el flujo completo

```bash
# Terminal A — levanta la app
demo/run-app.sh fake             # o: gemini, nvidia, ollama, nvidia,ollama

# Terminal B — úsala (cada comando envía el token de la persona correcta)
demo/live.sh request 500        # rosa: POST /transfers → RECEIVED
demo/live.sh watch              # sondea hasta APPROVED o HELD
demo/live.sh stream             # SSE: cambios de estado en vivo (Flux)
demo/live.sh decision           # long-poll: una respuesta cuando el screening decide (Mono)
demo/live.sh why                # analista: cláusulas, versión del prompt, proveedor usado
demo/live.sh settle             # operaciones: ejecuta el batch de liquidación ahora
demo/live.sh usage              # operaciones: gasto de IA frente al presupuesto mensual
demo/live.sh attack             # seis peticiones que la API debe rechazar: 401 · 401 · 401 · 403 · 404 · 403
```

```bash
# End-to-end sin red (~95 s)
demo/e2e.sh
# Una llamada real al modelo
demo/e2e.sh --real gemini
# Prueba de carga: ~3 000 req/s de ingreso en una laptop (ADR 0012)
demo/load.sh 20 64
```

### Estructura

```
java/        Java 25 + Spring Boot 4: transferencias bancarias evaluadas por un modelo.
             Siete módulos (transfer, account, screening, policy, usage, prompt, llm),
             cada uno con domain · application · infrastructure.
             Ver docs/spec/transfer-screening.md
docs/        Especificación, ADRs, decisiones de prompt, decisiones de producto,
             observabilidad, API, evidencias medidas
```

### Lo que hace el build cumplir

- **Arquitectura** (`ArchitectureTest` y `CoreIsCleanTest`, ArchUnit): `domain` y `application` no importan Spring,
  JSON, HTTP ni SDKs de LLMs; un repositorio solo lo usa su propio módulo; solo el módulo `llm` conoce a
  un proveedor; los módulos no tienen ciclos.
- **Auditoría en CI/CD**: `.claude/rules/architecture.md` (`paths: ['**/domain/**/*.java', '**/application/**/*.java']`) permite auditar automáticamente la regla de dependencia en cada Pull Request mediante Claude Code en modo *headless* (`claude -p`).
- **Estilo** (`config/checkstyle.xml`): ningún método supera diez líneas, cuatro parámetros
  ni complejidad ciclomática de cinco.
- **Configuración, no código**: proveedores (`llm.chain`, `llm.providers.*`), ids de modelo,
  precios, umbrales y almacenes (`storage.*`) viven en `application.yml`. Un proveedor
  deshabilitado o sin clave se convierte en `UnsupportedProvider`; nada se comenta ni descomenta.
- **Prompts y políticas como datos**: `resources/prompts/*.json`, `resources/policies/*.json`.
- **Contrato OpenAPI comprometido**: `docs/api/openapi.json` — el build falla si se desvía.

### Los almacenes también son detalles

H2 y adaptadores en memoria por defecto. Stack completo con Docker:

```bash
docker compose up -d
demo/run-app.sh fake --spring.profiles.active=postgres,redis,mongo
```

Las pruebas con contenedores se saltan automáticamente si Docker no está en ejecución.

### Seguridad

Todos los endpoints exigen un token bearer OAuth2 (Keycloak realm `bank`, o el emisor
local que usan los scripts de demo). El token se valida localmente — no se llama a
Keycloak en cada petición. Roles: `customer`, `compliance_analyst`, `operations`. Un
cliente solo opera sus propias cuentas. Ver [ADR 0013](docs/adr/0013-oauth2-resource-server-with-keycloak.md).

### Borde reactivo

`GET /transfers/{id}/events` → `Flux` como Server-Sent Events.
`GET /transfers/{id}/decision` → `Mono` (long-poll hasta que el screening decide).

10 000 seguidores medidos, p99 230 ms. Project Reactor vive **solo en** el adaptador de
entrega (`TransferTimeline`); el dominio y los casos de uso siguen imperativos sobre
hilos virtuales. Ver [ADR 0014](docs/adr/0014-reactive-at-the-edge-not-end-to-end.md).

---

### Patrones Avanzados: Agentes, Resiliencia y Gobernanza

#### 1. ¿Cómo se conecta el puerto `LlmPort` con el bucle agéntico?

En Clean Architecture, el puerto `LlmPort` expone el contrato abstracto que el núcleo necesita. En interacciones agénticas de múltiples turnos (*agentic loops*), el puerto retorna un `LlmExecutionResult` (`sealed interface` con `Success | Failure`) que incluye la señal explícita de terminación del modelo (`StopReason`):

- **`TOOL_USE`**: El modelo solicita ejecutar una herramienta; la capa de aplicación invoca `ToolExecutionPort` (p. ej. `McpToolExecutionAdapter`), registra el hallazgo en `Scratchpad` y reenvía el contexto en el siguiente turno.
- **`END_TURN`** / **`MAX_TOKENS`**: El bucle termina de forma determinista sin depender de heurísticas frágiles sobre texto libre.

```java
// Bucle agéntico en la capa de aplicación (ExecuteAgentLoopUseCaseImpl)
while (session.canContinue()) {
    LlmExecutionResult result = executeWithRetry(buildRequest(session, tier, prompt));
    if (!(result instanceof LlmExecutionResult.Success step) || step.stopReason() != StopReason.TOOL_USE) {
        return result;
    }
    session = applyTools(session, step);
}
```

#### 2. Gestión de contexto (`CaseFacts` y `Scratchpad`)

Para mitigar la degradación por resumización progresiva (*lossy progressive summarization*) y el efecto *lost in the middle* en sesiones largas, el `record` inmutable `CaseFacts` inyecta los identificadores y reglas de negocio críticas en cada turno (`asContextBlock()`), mientras `Scratchpad` acumula los resultados intermedios de herramientas sin mutar el estado previo.

#### 3. Errores estructurados y resiliencia multiproveedor

Las respuestas y excepciones heterogéneas de Claude (`tool_use`), OpenAI (`tool_calls`), Gemini u Ollama se traducen exclusivamente en el adaptador a un `LlmError` estructurado del dominio/aplicación:

```java
public record LlmError(Category category, String code, String message, boolean isRetryable) {
    public enum Category { TRANSIENT, VALIDATION, BUSINESS, PERMISSION }
}
```

- **`TRANSIENT` (`isRetryable = true`)**: Timeouts, HTTP 429 o 5xx; el caso de uso o la cadena de respaldo (*fallback chain*) reintenta o conmuta de proveedor.
- **`VALIDATION` / `BUSINESS` / `PERMISSION` (`isRetryable = false`)**: Evita malgastar tokens y ejecuta un cierre seguro (*fail-closed*) hacia revisión humana.

#### 4. Verificación automática con ArchUnit (`CoreIsCleanTest`)

```java
@AnalyzeClasses(packages = "com.codigosintetico.llmport", importOptions = ImportOption.DoNotIncludeTests.class)
class CoreIsCleanTest {

    @ArchTest
    static final ArchRule CORE_MUST_NOT_IMPORT_INFRASTRUCTURE_OR_SDKS = noClasses()
            .that().resideInAnyPackage("..domain..", "..application..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(
                    "..infrastructure..",
                    "org.springframework..",
                    "tools.jackson..",
                    "com.fasterxml.jackson..",
                    "reactor..");
}
```

Si un desarrollador o agente importa un SDK externo dentro de `domain` o `application`, `./mvnw verify` falla de inmediato.

#### 5. ¿Dónde entran modelos no generativos como JEV / JEPA?

Modelos de arquitectura predictiva conjunta o espacio latente (**JEV / JEPA**), visión o SLMs locales entran exactamente en el **anillo exterior (`infrastructure`) como un adaptador** que implementa un puerto del núcleo (por ejemplo, `FeatureExtractorPort` o `PredictionPort` en `application/ports/out`). Clean Architecture no solo independiza del proveedor comercial, sino del **paradigma del modelo**: los casos de uso no cambian una sola línea si el modelo generativo se complementa o reemplaza por un modelo predictivo en espacio latente.

---

## Article / Artículo

- 🇬🇧 [*The Model Is a Detail: Clean Architecture for AI Agents*](https://medium.com/@sergioide007/the-model-is-a-detail-clean-architecture-for-ai-agents-63f0f9a11a9f) — Medium
- 🇪🇸 [*El modelo es un detalle: Clean Architecture para agentes de IA*](https://www.linkedin.com/pulse/el-modelo-es-un-detalle-clean-architecture-para-de-ia-perez-ruiz-b6vee/) — LinkedIn

## Note on model identifiers

Model ids (see `java/src/main/resources/application.yml`) and SDK signatures are **ephemeral**.
The pattern — port + adapter — is what is stable. Verify the current provider SDK before deploying.

## Companion frontend / Frontend asociado (`model-is-a-detail-fe`)

Companion frontend repository: [`sergioide007/model-is-a-detail-fe`](https://github.com/sergioide007/model-is-a-detail-fe/) (**React**, **TypeScript**, **Vite**, and **Playwright** end-to-end tests).

### Boundary Between Backend (`model-is-a-detail`) and Frontend (`model-is-a-detail-fe`)

- **Core and rules in the backend (`model-is-a-detail`)**: concentrates the domain, deterministic orchestration/rules, integration with models/agents behind ports, and final authority over operations, business validations, and states.
- **Presentation and preventative validation in the frontend (`model-is-a-detail-fe`)**: handles data capture, early UI validations, visual state mapping, and consumption of the contracts exposed by the backend through a typed API layer.

### Frontera entre Backend (`model-is-a-detail`) y Frontend (`model-is-a-detail-fe`)

- **Núcleo y reglas en el backend (`model-is-a-detail`)**: concentra el dominio, la orquestación/reglas deterministas, la integración con modelos/agentes detrás de puertos y la autoridad final sobre operaciones, validaciones de negocio y estados.
- **Presentación y validación preventiva en el frontend (`model-is-a-detail-fe`)**: gestiona la captura de datos, validaciones tempranas de interfaz, mapeo visual de estados y consumo de los contratos expuestos por el backend mediante una capa API tipada.

## License

MIT © Sergio Perez Ruiz. See [LICENSE](LICENSE).
