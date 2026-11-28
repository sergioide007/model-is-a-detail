# The Development Story — «El modelo es un detalle»

> This document tells the story of the project from first principles to production-ready
> code: why the problem matters, how the design evolved, what was decided and why, what
> was measured, and what was deliberately left out.
>
> Every claim that can be verified has a command next to it.

🇬🇧 [English](#english) · 🇪🇸 [Español](#español)

---

## English

### The problem

Here is a simplified version of what AI-integrated systems often look like after a few
sprints:

```java
// What we want to avoid
public String screenTransfer(Transfer t) {
    var client = AnthropicClient.builder()
        .apiKey(System.getenv("ANTHROPIC_API_KEY"))   // infrastructure
        .build();
    var msg = client.messages().create(
        CreateMessageParams.builder()
            .model("claude-opus-4-5")                 // ephemeral detail
            .maxTokens(256)
            .addUserMessage("Is this suspicious? Amount: "
                + t.amount() + " from " + t.source()) // PII leaking into the prompt
            .build());
    String text = msg.content().get(0).text().text();
    if (text.contains("suspicious")) {                // string parsing as a business rule
        t.setStatus("REJECTED");                      // the model decides
        ledger.debit(t.source(), t.amount());         // money moves here
    }
    return text;
}
```

This one method has six concerns: credential management, provider selection, prompt
construction, response parsing, business decision and ledger operation. When Anthropic
changes its API, the business rule breaks. When the model is unavailable, money stops
moving. When the prompt leaks PII, compliance asks why.

**The port pattern is not a new idea.** Robert C. Martin described it for databases in
*Clean Architecture* (2017). The claim of this project is that it applies equally —
and perhaps more urgently — to language models.

---

### The thesis

> The model drafts an opinion. Deterministic rules decide.
> Only the ledger moves money.
> Changing providers is a one-line config change, and the build prevents that from ever
> stopping being true.

This is [ADR 0001](adr/0001-the-model-is-a-detail.md). Every other decision in this
project is a consequence of it.

---

### How the design evolved

#### v0 · The naïve version (what the articles describe)

The [Medium article](https://medium.com/@sergioide007/the-model-is-a-detail-clean-architecture-for-ai-agents-63f0f9a11a9f)
and the [LinkedIn piece](https://www.linkedin.com/pulse/el-modelo-es-un-detalle-clean-architecture-para-de-ia-perez-ruiz-b6vee/)
capture the first idea: a single `LlmPort` interface in TypeScript and Java, with one
fake and one real adapter, applied to a code-review use case. The lesson is already
there in 40 lines:

```typescript
// The port — knows no provider
export interface LlmPort {
  complete(system: string, user: string, tier: TaskTier): Promise<LlmResult>;
}

// The use case — depends on the port, not on Anthropic or OpenAI
export class ReviewCodeUseCase {
  constructor(private readonly llm: LlmPort) {}

  async run(diff: string): Promise<Review> {
    const result = await this.llm.complete(
      "You are a senior reviewer. Return JSON: {verdict, comments[]}.",
      `Review this diff:\n${diff}`,
      "balanced",   // a tier, not a model id
    );
    return JSON.parse(result.text) as Review;
  }
}
```

The TypeScript version of this first idea was removed from this repository: the talk and the code are Java.
The pattern is the same; the Java module takes it further.

#### v1 · A real domain (commit `2ed2952`)

A code-review example is clean but abstract. To show the pattern under realistic
conditions — concurrency, money, compliance, security — the domain was replaced with
bank transfers screened by a model. This forced decisions the toy example avoided:

- What happens when the model is unavailable? (`HELD`, not an exception)
- What happens when it returns prose instead of JSON? (`HELD`, never parsed as a decision)
- Who moves the money? (the ledger batch, never the model's output)
- How do you test this without spending API quota? (the `FakeLlmPort`, indistinguishable from real)

#### v2 · What the build enforces (commit `da6721f` → `e1e1802`)

The pattern alone is not enough. Code drifts. Agents write plausible changes. A second
developer, three months later, imports `GeminiClient` into a use case to «just this once»
skip the port. The build must make that impossible:

| Concern | Enforcement |
|---|---|
| Architecture | ArchUnit: `domain` and `application` have no Spring, no JSON, no vendor |
| Style | Checkstyle: 10-line methods, cyclomatic complexity ≤ 5 |
| API | `ApiContractTest`: build fails if OpenAPI contract drifts |
| Prompts | JSON assets with version and id, never string constants |
| Stores | In-memory by default, real stores by profile — no code changes |

#### v3 · AI agents writing the code (commit `b0cfa10`)

The final layer: coding agents (`Claude Code`) were used to build parts of the system,
under explicit guardrails:

```mermaid
flowchart LR
    edit["Agent edits a file"] --> hook{"Core file?<br/>.claude/hooks/protect-core.js"}
    hook -->|yes| ask["Developer approves<br/>or the edit stops"]
    hook -->|no| build["./mvnw verify"]
    build --> pr["Pull request with template:<br/>core touched? which rule ids?"]
    pr --> owners{"CODEOWNERS<br/>required review"}
    owners --> merge([merge])
```

The hook (`protect-core.js`) stops the agent before it edits a business rule and asks for
human approval. It is a convenience — a motivated agent can bypass a local hook. The
real controls are CI and `CODEOWNERS` with branch protection ([ADR 0011](adr/0011-ai-agents-change-code-behind-guardrails.md)).

**What the agent did well:** infrastructure adapters, test scaffolding, documentation.

**What it got wrong:** model ids (deprecated within days of writing them), configuration
details that compiled but changed behaviour, optimistic claims about performance it had
not measured.

**The lesson from building with agents:** every claim needs a command. If it cannot be
reproduced with a single command, it does not count.

---

### The fifteen decisions

Each decision below links to its full record. The format is: decision · what it costs · what it enforces.

| # | Decision | Cost | Enforced by |
|---|---|---|---|
| [ADR 0001](adr/0001-the-model-is-a-detail.md) | `LlmGateway` port hides every provider | One interface + one adapter per wire format | ArchUnit ARC-1, ARC-2 |
| [ADR 0002](adr/0002-modular-monolith-private-repositories.md) | Seven modules; a repository is private to its module | Thin pass-through service methods | ArchUnit ARC-3, ARC-4, ARC-6 |
| [ADR 0003](adr/0003-providers-selected-by-configuration.md) | Providers are strategies in YAML; `UnsupportedProvider` as null object | No commented-out code, ever | Config validation at startup |
| [ADR 0004](adr/0004-prompts-as-versioned-json.md) | Prompts are versioned JSON files, not string constants | One indirection to read a prompt | Stored with every screening case |
| [ADR 0005](adr/0005-fail-closed-and-budget-guard.md) | Model drafts; rules decide; budget has a ceiling | More human reviews when model fails | `ScreeningPolicy`, `BudgetedLlm` |
| [ADR 0006](adr/0006-ten-line-methods-enforced.md) | Ten-line methods, cyclomatic complexity ≤ 5 | More small methods | Checkstyle in `./mvnw verify` |
| [ADR 0007](adr/0007-stores-chosen-by-configuration.md) | H2 by default; PostgreSQL, Redis, Mongo by profile | In-memory adapters for all stores | Spring profiles |
| [ADR 0008](adr/0008-asynchronous-screening-and-batch-settlement.md) | Intake is `202`; screening is a worker; settlement is a batch | Up to 1 s screening delay; transfers table is the queue | Virtual threads, `Gatherers` |
| [ADR 0009](adr/0009-committed-api-contract.md) | OpenAPI contract is a committed file; build fails on drift | Contract must be updated with the code | `ApiContractTest` |
| [ADR 0010](adr/0010-business-journal-behind-a-port.md) | Logs carry codes and masked accounts, never names or prompts | Harder to debug a case without the screening API | `TransferJournal` port |
| [ADR 0011](adr/0011-ai-agents-change-code-behind-guardrails.md) | Agents stop at core files and ask; CI and CODEOWNERS are the real gate | Branch protection not yet enabled | `.claude/hooks/protect-core.js` |
| [ADR 0012](adr/0012-capacity-is-measured-not-claimed.md) | Publish measured numbers with machine and command, not TPS claims | Numbers are from a laptop, not production | `demo/load.sh`, evidence files |
| [ADR 0013](adr/0013-oauth2-resource-server-with-keycloak.md) | OAuth2 bearer; validate locally; `customer` acts only on own accounts | 5-minute token lifetime | `SecurityHttpTest` (14 cases) |
| [ADR 0014](adr/0014-reactive-at-the-edge-not-end-to-end.md) | `Flux`/`Mono` only in the delivery adapter; domain stays imperative | Reactor stays out of the domain | ArchUnit ARC-1, ARC-2 |
| [ADR 0015](adr/0015-stateless-pods-and-memory-measured-against-the-container.md) | Memory limit is the container's cgroup, not the host | JVM heap alone does not predict OOMKill | `GET /runtime/memory`, `demo/container.sh` |

---

### The ten product decisions

Architecture tells you *how* to build. Product decisions tell you *what* risk the business accepts.

| # | Decision | Trade-off |
|---|---|---|
| [PD-1](product/decisions.md) | Accept instantly (`202`), screen in the background | Customer does not know the outcome immediately |
| [PD-2](product/decisions.md) | Model can only `APPROVE` or `HELD` — never `REJECT` | More cases go to human review when model fails |
| [PD-3](product/decisions.md) | Transfers ≥ 10 000 PEN always need a human, even if the model says clear | Slower settlement for large amounts |
| [PD-4](product/decisions.md) | The reviewer who releases is the authenticated analyst — the request body is ignored | Traceability over convenience |
| [PD-5](product/decisions.md) | Settlement runs in a batch (23:00), not in-line | Money does not move immediately |
| [PD-6](product/decisions.md) | LLM spend has a monthly ceiling; at 80% degrade to `FAST`; at 100% hold | Quality drops at end of month |
| [PD-7](product/decisions.md) | `FAST` tier below 1 000 PEN; `BALANCED` to 10 000; `QUALITY` above | Pay more only where risk justifies it |
| [PD-8](product/decisions.md) | Logs carry masked accounts and codes, never names or model text | Debugging a case requires the API |
| [PD-9](product/decisions.md) | ⚠️ **Open:** what personal data reaches the model provider? | Currently: names in the prompt. Options: pseudonymous ids, on-prem model |
| [PD-10](product/decisions.md) | A customer reads only their own transfers — foreign id returns `404` | Support cannot use a customer token to view another account |

---

### What was measured, not claimed

Every number in this table was produced on a specific machine with a specific command.
Two runs of the same configuration differ by ~20%; a laptop is a noisy instrument.

| Claim | Number | Machine | Command | Evidence |
|---|---|---|---|---|
| Intake throughput | ~3 000 req/s | i7-10850H, 32 GB, Windows 11, H2, in-memory | `demo/load.sh 20 64` | [`docs/evidence/2026-11-11/6-load.txt`](evidence/2026-11-11/6-load.txt) |
| Synchronous logging cost | ~20% throughput, ~2× p99 | same | `demo/load.sh 20 64` with `WARN` | same |
| Screening throughput | ~14 transfers/s | same, `concurrency: 4`, `batch-size: 20` | `demo/e2e.sh` | same |
| Reactive: 10 000 followers | p99 230 ms, 10 000/10 000 delivered | same | `demo/followers.sh` | [`docs/evidence/2026-11-11/8-reactive.txt`](evidence/2026-11-11/8-reactive.txt) |
| Reactive: polling replaced | ~40 000 reads/s → ~670 reads/s | same | — | same |
| Container: 768 MB limit | JVM detects limit; heap + non-heap fits | Docker Desktop, cgroup v2 | `demo/container.sh 768m` | [`docs/evidence/2026-11-15/1-container-768.txt`](evidence/2026-11-15/1-container-768.txt) |
| Container: 256 MB limit | OOMKilled with heap at 35% | same | `demo/container.sh 256m` | [`docs/evidence/2026-11-15/2-container-256-oomkilled.txt`](evidence/2026-11-15/2-container-256-oomkilled.txt) |
| Keycloak + load | 3 773 req/s, p99 199 ms | same | `ISSUER=keycloak demo/load.sh 20 64` | [`docs/evidence/2026-11-11/7-security.txt`](evidence/2026-11-11/7-security.txt) |
| Real Gemini call | 3.7 s, 248 + 49 tokens | same | `demo/e2e.sh --real gemini` | [`docs/evidence/2026-11-15/4-real-gemini.txt`](evidence/2026-11-15/4-real-gemini.txt) |
| Privacy scan | 0 matches for names, accounts, keys, prompts in logs | same | `demo/evidence.sh` | [`docs/evidence/2026-11-11/4-privacy-scan.txt`](evidence/2026-11-11/4-privacy-scan.txt) |

Reproduce all evidence (no real model calls, ~7 minutes):

```bash
cd java
demo/evidence.sh ../docs/evidence/$(date +%F) --load
```

---

### What is deliberately missing

Intellectual honesty is part of the design. This is what the system does not have, and
why it matters.

| Missing | Why it matters | Where the gap is acknowledged |
|---|---|---|
| Production numbers | All measurements are on a laptop with H2 | ADR 0012 |
| Model quality evaluation | Fake proves the rules; nothing proves the model is right | docs/evidence/README.md |
| Prompt injection sanitisation | Worst case today: a confident «clear» below the threshold — the ledger still decides | ADR 0005, PD-9 |
| DPoP / mTLS | FAPI 2.0 for payments requires client-bound tokens | ADR 0013 |
| Branch protection on GitHub | CODEOWNERS reviews are advisory until it is enabled | ADR 0011 |
| Lease timeout for stuck `SCREENING` | A worker that dies mid-claim leaves the transfer stuck | ADR 0008 |
| Rate limit per provider per minute | Budget guards monthly spend; a spike within a minute is not capped | ADR 0005 |
| Mutation testing (PIT) | Rule tests could be weakened together with the rule | ADR 0011 |

---

## Español

### El problema

Así lucen los sistemas integrados con IA después de unos cuantos sprints:

```java
// Lo que queremos evitar
public String screenTransfer(Transfer t) {
    var client = AnthropicClient.builder()
        .apiKey(System.getenv("ANTHROPIC_API_KEY"))   // infraestructura
        .build();
    var msg = client.messages().create(
        CreateMessageParams.builder()
            .model("claude-opus-4-5")                 // detalle efímero
            .maxTokens(256)
            .addUserMessage("¿Es sospechoso? Monto: "
                + t.amount() + " de " + t.source())  // PII en el prompt
            .build());
    String text = msg.content().get(0).text().text();
    if (text.contains("sospechoso")) {                // parsing de texto como regla de negocio
        t.setStatus("REJECTED");                      // el modelo decide
        ledger.debit(t.source(), t.amount());         // el dinero se mueve aquí
    }
    return text;
}
```

Este método tiene seis responsabilidades: credenciales, selección de proveedor, construcción
del prompt, parseo de la respuesta, decisión de negocio y operación del libro mayor. Cuando
Anthropic cambia su API, la regla de negocio se rompe. Cuando el modelo no está disponible,
el dinero deja de moverse. Cuando el prompt filtra PII, cumplimiento pregunta por qué.

**El patrón puerto no es una idea nueva.** Robert C. Martin lo describió para bases de datos
en *Clean Architecture* (2017). La afirmación de este proyecto es que se aplica igual —y
quizás con más urgencia— a los modelos de lenguaje.

---

### La tesis

> El modelo redacta una opinión. Las reglas deterministas deciden.
> Solo el libro mayor mueve dinero.
> Cambiar de proveedor es una línea de configuración, y el build impide que eso deje de ser cierto.

Esto es el [ADR 0001](adr/0001-the-model-is-a-detail.md). Cada otra decisión de este
proyecto es una consecuencia de él.

---

### Cómo evolucionó el diseño

#### v0 · La versión inicial (lo que describen los artículos)

El [artículo en Medium](https://medium.com/@sergioide007/the-model-is-a-detail-clean-architecture-for-ai-agents-63f0f9a11a9f)
y el [texto en LinkedIn](https://www.linkedin.com/pulse/el-modelo-es-un-detalle-clean-architecture-para-de-ia-perez-ruiz-b6vee/)
capturan la primera idea: una interfaz `LlmPort` en TypeScript y Java, con un adaptador
fake y uno real, aplicada a un caso de uso de revisión de código. La lección ya está en
40 líneas:

```typescript
// El puerto — no conoce a ningún proveedor
export interface LlmPort {
  complete(system: string, user: string, tier: TaskTier): Promise<LlmResult>;
}

// El caso de uso — depende del puerto, nunca de Anthropic u OpenAI
export class ReviewCodeUseCase {
  constructor(private readonly llm: LlmPort) {}

  async run(diff: string): Promise<Review> {
    const result = await this.llm.complete(
      "You are a senior reviewer. Return JSON: {verdict, comments[]}.",
      `Review this diff:\n${diff}`,
      "balanced",   // un nivel, no un id de modelo
    );
    return JSON.parse(result.text) as Review;
  }
}
```

La versión TypeScript de esta primera idea se retiró de este repositorio: la charla y el código son Java.
El patrón es el mismo; el módulo Java lo lleva más lejos.

#### v1 · Un dominio real (commit `2ed2952`)

Un ejemplo de revisión de código es limpio pero abstracto. Para mostrar el patrón bajo
condiciones realistas —concurrencia, dinero, cumplimiento, seguridad— el dominio se
reemplazó con transferencias bancarias evaluadas por un modelo. Esto obligó a decisiones
que el ejemplo de juguete evitaba:

- ¿Qué pasa cuando el modelo no está disponible? (`HELD`, no una excepción)
- ¿Qué pasa cuando devuelve texto libre en vez de JSON? (`HELD`, nunca parseado como decisión)
- ¿Quién mueve el dinero? (el batch del libro mayor, nunca la salida del modelo)
- ¿Cómo pruebas esto sin gastar cuota de API? (el `FakeLlmPort`, indistinguible del real)

#### v2 · Lo que el build hace cumplir (commits `da6721f` → `e1e1802`)

El patrón solo no es suficiente. El código deriva. Los agentes escriben cambios plausibles.
Un segundo desarrollador, tres meses después, importa `GeminiClient` en un caso de uso
para «solo esta vez» saltarse el puerto. El build debe hacer eso imposible:

| Aspecto | Mecanismo |
|---|---|
| Arquitectura | ArchUnit: `domain` y `application` sin Spring, JSON ni proveedores |
| Estilo | Checkstyle: métodos de 10 líneas, complejidad ciclomática ≤ 5 |
| API | `ApiContractTest`: el build falla si el contrato OpenAPI se desvía |
| Prompts | Assets JSON con versión e id, nunca constantes de texto |
| Almacenes | En memoria por defecto, reales por perfil — sin cambios de código |

#### v3 · Agentes de IA escribiendo el código (commit `b0cfa10`)

La capa final: agentes de código (`Claude Code`) se usaron para construir partes del
sistema, con guardarraíles explícitos. La meta-afirmación del proyecto es esta:

> Los mismos principios que hacen que el código sea mantenible cuando el modelo es un
> proveedor externo, también hacen que el código sea mantenible cuando el agente que
> lo escribe es una IA.

**Qué hizo bien el agente:** adaptadores de infraestructura, scaffolding de tests, documentación.

**Qué se equivocó:** ids de modelos (deprecados días después de escribirlos), detalles de
configuración que compilaban pero cambiaban el comportamiento, afirmaciones sobre rendimiento
que no había medido.

**La lección de construir con agentes:** toda afirmación necesita un comando. Si no se puede
reproducir con un solo comando, no cuenta.

---

### Las quince decisiones

Cada decisión enlaza a su registro completo. El formato es: decisión · qué cuesta · qué hace cumplir.

| # | Decisión | Costo | Lo hace cumplir |
|---|---|---|---|
| [ADR 0001](adr/0001-the-model-is-a-detail.md) | Puerto `LlmGateway` oculta todo proveedor | Una interfaz + un adaptador por formato de red | ArchUnit ARC-1, ARC-2 |
| [ADR 0002](adr/0002-modular-monolith-private-repositories.md) | Siete módulos; el repositorio es privado a su módulo | Métodos de servicio thin | ArchUnit ARC-3, ARC-4, ARC-6 |
| [ADR 0003](adr/0003-providers-selected-by-configuration.md) | Proveedores como estrategias en YAML; `UnsupportedProvider` como null object | Nunca código comentado | Validación de configuración al arrancar |
| [ADR 0004](adr/0004-prompts-as-versioned-json.md) | Prompts son archivos JSON versionados, no constantes | Una indirección para leer un prompt | Almacenado con cada caso de screening |
| [ADR 0005](adr/0005-fail-closed-and-budget-guard.md) | El modelo redacta; las reglas deciden; el presupuesto tiene techo | Más revisiones humanas cuando el modelo falla | `ScreeningPolicy`, `BudgetedLlm` |
| [ADR 0006](adr/0006-ten-line-methods-enforced.md) | Métodos de 10 líneas, complejidad ciclomática ≤ 5 | Más métodos pequeños | Checkstyle en `./mvnw verify` |
| [ADR 0007](adr/0007-stores-chosen-by-configuration.md) | H2 por defecto; PostgreSQL, Redis, Mongo por perfil | Adaptadores en memoria para todos los almacenes | Perfiles de Spring |
| [ADR 0008](adr/0008-asynchronous-screening-and-batch-settlement.md) | Ingreso es `202`; el screening es un worker; la liquidación es un batch | Hasta 1 s de retraso; la tabla de transferencias es la cola | Hilos virtuales, `Gatherers` |
| [ADR 0009](adr/0009-committed-api-contract.md) | El contrato OpenAPI es un archivo comprometido; el build falla en desviación | El contrato debe actualizarse con el código | `ApiContractTest` |
| [ADR 0010](adr/0010-business-journal-behind-a-port.md) | Los logs llevan códigos y cuentas enmascaradas, nunca nombres ni prompts | Depurar un caso exige la API de screening | Puerto `TransferJournal` |
| [ADR 0011](adr/0011-ai-agents-change-code-behind-guardrails.md) | Los agentes se detienen en archivos del núcleo y piden permiso; CI y CODEOWNERS son el control real | Branch protection no habilitado aún | `.claude/hooks/protect-core.js` |
| [ADR 0012](adr/0012-capacity-is-measured-not-claimed.md) | Publicar números medidos con máquina y comando, no afirmaciones de TPS | Números de laptop, no de producción | `demo/load.sh`, archivos de evidencia |
| [ADR 0013](adr/0013-oauth2-resource-server-with-keycloak.md) | Bearer OAuth2; validación local; `customer` actúa solo sobre sus cuentas | Tokens de 5 minutos | `SecurityHttpTest` (14 casos) |
| [ADR 0014](adr/0014-reactive-at-the-edge-not-end-to-end.md) | `Flux`/`Mono` solo en el adaptador de entrega; el dominio sigue imperativo | Reactor fuera del dominio | ArchUnit ARC-1, ARC-2 |
| [ADR 0015](adr/0015-stateless-pods-and-memory-measured-against-the-container.md) | El límite de memoria es el cgroup del contenedor, no el host | El heap de la JVM solo no predice un OOMKill | `GET /runtime/memory`, `demo/container.sh` |

---

### Las diez decisiones de producto

La arquitectura dice *cómo* construir. Las decisiones de producto dicen *qué* riesgo
acepta el negocio.

| # | Decisión | Sacrificio |
|---|---|---|
| [PD-1](product/decisions.md) | Aceptar al instante (`202`), evaluar en segundo plano | El cliente no sabe el resultado de inmediato |
| [PD-2](product/decisions.md) | El modelo solo puede llevar a `APPROVED` o `HELD` — nunca a `REJECTED` | Más casos en la cola humana cuando el modelo falla |
| [PD-3](product/decisions.md) | Transferencias ≥ 10 000 PEN siempre pasan por una persona | Liquidación más lenta para montos altos |
| [PD-4](product/decisions.md) | Quien libera es el analista autenticado — el cuerpo de la petición se ignora | Trazabilidad sobre comodidad |
| [PD-5](product/decisions.md) | La liquidación corre en un batch (23:00), no en línea | El dinero no se mueve de inmediato |
| [PD-6](product/decisions.md) | El gasto en IA tiene techo mensual; al 80% degradar a `FAST`; al 100% retener | La calidad baja a fin de mes |
| [PD-7](product/decisions.md) | `FAST` bajo 1 000 PEN; `BALANCED` hasta 10 000; `QUALITY` desde ahí | Pagar más solo donde el riesgo lo justifica |
| [PD-8](product/decisions.md) | Los logs llevan cuentas enmascaradas y códigos, nunca nombres ni texto del modelo | Depurar un caso requiere la API |
| [PD-9](product/decisions.md) | ⚠️ **Pendiente:** ¿qué datos personales llegan al proveedor del modelo? | Hoy: nombres en el prompt. Opciones: ids seudónimos, modelo on-prem |
| [PD-10](product/decisions.md) | Un cliente solo ve sus propias transferencias — id ajeno devuelve `404` | Soporte no puede usar token de cliente para ver otra cuenta |

---

### Lo que se midió, no lo que se afirmó

Cada número de esta tabla fue producido en una máquina específica con un comando específico.
Dos corridas de la misma configuración difieren ~20%; una laptop es un instrumento ruidoso.

| Afirmación | Número | Máquina | Comando | Evidencia |
|---|---|---|---|---|
| Throughput de ingreso | ~3 000 req/s | i7-10850H, 32 GB, Windows 11, H2, en memoria | `demo/load.sh 20 64` | [`docs/evidence/2026-11-11/6-load.txt`](evidence/2026-11-11/6-load.txt) |
| Costo del logging síncrono | ~20% del throughput, ~2× p99 | mismo | `demo/load.sh 20 64` con `WARN` | mismo |
| Throughput de screening | ~14 transferencias/s | mismo, `concurrency: 4`, `batch-size: 20` | `demo/e2e.sh` | mismo |
| Reactivo: 10 000 seguidores | p99 230 ms, 10 000/10 000 entregados | mismo | `demo/followers.sh` | [`docs/evidence/2026-11-11/8-reactive.txt`](evidence/2026-11-11/8-reactive.txt) |
| Reactivo: polling reemplazado | ~40 000 lecturas/s → ~670 lecturas/s | mismo | — | mismo |
| Contenedor: límite 768 MB | La JVM detecta el límite; heap + non-heap caben | Docker Desktop, cgroup v2 | `demo/container.sh 768m` | [`docs/evidence/2026-11-15/1-container-768.txt`](evidence/2026-11-15/1-container-768.txt) |
| Contenedor: límite 256 MB | OOMKilled con el heap al 35% | mismo | `demo/container.sh 256m` | [`docs/evidence/2026-11-15/2-container-256-oomkilled.txt`](evidence/2026-11-15/2-container-256-oomkilled.txt) |
| Keycloak + carga | 3 773 req/s, p99 199 ms | mismo | `ISSUER=keycloak demo/load.sh 20 64` | [`docs/evidence/2026-11-11/7-security.txt`](evidence/2026-11-11/7-security.txt) |
| Llamada real a Gemini | 3,7 s, 248 + 49 tokens | mismo | `demo/e2e.sh --real gemini` | [`docs/evidence/2026-11-15/4-real-gemini.txt`](evidence/2026-11-15/4-real-gemini.txt) |
| Scan de privacidad | 0 coincidencias de nombres, cuentas, claves, prompts en logs | mismo | `demo/evidence.sh` | [`docs/evidence/2026-11-11/4-privacy-scan.txt`](evidence/2026-11-11/4-privacy-scan.txt) |

Reproducir todas las evidencias (sin llamadas reales al modelo, ~7 minutos):

```bash
cd java
demo/evidence.sh ../docs/evidence/$(date +%F) --load
```

---

### Lo que falta, deliberadamente

La honestidad intelectual es parte del diseño. Esto es lo que el sistema no tiene.

| Lo que falta | Por qué importa | Dónde se reconoce |
|---|---|---|
| Números en producción | Todas las mediciones son en laptop con H2 | ADR 0012 |
| Evaluación de calidad del modelo | El fake prueba las reglas; nada prueba que el modelo acierta | docs/evidence/README.md |
| Sanitización contra prompt injection | El peor caso hoy: un «claro» confiado bajo el umbral — el libro mayor sigue decidiendo | ADR 0005, PD-9 |
| DPoP / mTLS | FAPI 2.0 para pagos exige tokens ligados al cliente | ADR 0013 |
| Branch protection en GitHub | Las revisiones de CODEOWNERS son consultivas hasta que se habilita | ADR 0011 |
| Lease timeout para `SCREENING` atascado | Un worker que muere a mitad deja la transferencia atascada | ADR 0008 |
| Rate limit por proveedor por minuto | El presupuesto guarda el gasto mensual; un pico en un minuto no tiene tope | ADR 0005 |
| Mutation testing (PIT) | Las pruebas de reglas podrían debilitarse junto con la regla | ADR 0011 |
