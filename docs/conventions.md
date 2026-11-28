# Convenciones del equipo

Qué valida el equipo técnico antes de aceptar un cambio en este repositorio. Cada
convención dice **qué**, **por qué** y **quién la hace cumplir**. Si la hace cumplir el
build, no se discute en la revisión: se arregla.

Leyenda: `[CI]` lo verifica el build o CI · `[REVISIÓN]` lo verifica quien revisa · `[HOOK]` lo pide un hook

---

## 1. Capas y módulos

| Convención | Por qué | Quién |
|---|---|---|
| `domain` solo depende de `domain` y del JDK | Las reglas sobreviven a cualquier framework | `[CI]` ARC-1 |
| `application` no importa Spring, JSON, HTTP ni SQL | El caso de uso se prueba en milisegundos y sin red | `[CI]` ARC-2 |
| Un `*Repository` solo se usa dentro de su módulo; los demás llaman a su `*Service` | Cada tabla tiene un dueño | `[CI]` ARC-3 |
| Los controllers hablan con servicios y casos de uso, nunca con repositorios ni con `llm` | El HTTP es un detalle | `[CI]` ARC-4 |
| Solo el módulo `llm` conoce a un proveedor | Cambiar de proveedor es configuración | `[CI]` ARC-5 |
| Sin ciclos entre módulos | Un módulo debe poder extraerse a un servicio | `[CI]` ARC-6 |
| Lo que sale del caso de uso hacia el mundo (logs, auditoría, eventos) sale por un **puerto** en `application` | ARC-2 sigue valiendo; el adaptador se cambia sin tocar la regla | `[REVISIÓN]` ADR 0010 |

## 2. Código

| Convención | Por qué | Quién |
|---|---|---|
| Métodos de máximo 10 líneas, 4 parámetros y complejidad ciclomática 5 | Un método que no cabe en la cabeza no se revisa bien | `[CI]` Checkstyle |
| Sin comentarios explicativos: el nombre del método es el comentario | Los comentarios mienten con el tiempo; los nombres se refactorizan | `[REVISIÓN]` |
| Nombres del negocio: `releaseAfterHumanReview`, `decideFailingClosed`, `settleChunkAtomically` | Un auditor lee el caso de uso | `[REVISIÓN]` |
| `record` para valores y agregados inmutables; las transiciones devuelven una copia nueva | Sin estado compartido entre hilos virtuales | `[REVISIÓN]` |
| `enum` para estados y códigos cerrados (`TransferStatus`, `TaskTier`, `ScreeningDecision`, `ScreeningGround`, `FakeScenario`, `ProviderType`) | El compilador conoce todos los casos; los logs y la API usan códigos, no prosa | `[REVISIÓN]` |
| `sealed interface` + `switch` exhaustivo para resultados con datos distintos (`TierGrant`, `Evidence`) | Agregar un caso rompe la compilación donde falte tratarlo; reemplaza al Visitor | `[REVISIÓN]` |
| Nada comentado ni `if (enabled)`: lo opcional es un Null Object (`UnsupportedProvider`) o un bean condicional | Una sola forma de apagar algo | `[REVISIÓN]` |
| Ids de modelo, precios, umbrales y almacenes solo en `application.yml` | Cambian cada mes; el código no | `[CI]` LLM-4 (búsqueda en revisión) |
| Prompts y políticas como JSON versionado (`id`, `version` semántica) | Un cambio de prompt es un cambio de comportamiento con versión | `[REVISIÓN]` PRM-1 |

## 3. Llamadas HTTPS salientes (proveedores LLM, embeddings)

| Convención | Por qué | Quién |
|---|---|---|
| Solo `https://` salvo `localhost` (Ollama) | Datos de clientes en tránsito | `[REVISIÓN]` |
| Timeout de lectura explícito (`llm.timeout`, hoy 45 s) en el `RestClient` | Un proveedor colgado no puede retener hilos ni transferencias | `[REVISIÓN]` |
| La clave va en cabecera (`Authorization`, `x-goog-api-key`, `x-api-key`), nunca en la URL | Las URL terminan en logs y proxies | `[REVISIÓN]` |
| Claves solo desde variables de entorno o `.env` (ignorado por git); nunca en YAML versionado | Una clave en git es una clave pública | `[CI]` escaneo en revisión |
| Todo error de red se traduce a `LlmUnavailable` en el adaptador | La cadena y la regla fail-closed solo conocen ese error | `[CI]` `HttpProvidersTest` |
| Ningún reintento dentro del adaptador; el respaldo es la cadena (`llm.chain`) | Reintentar dentro multiplica costo y latencia sin que nadie lo vea | `[REVISIÓN]` ADR 0003 |
| El error se registra con `PrivateData.freeText` (una línea, sin secretos, truncado) | Los cuerpos de error de los proveedores pueden traer eco de cabeceras | `[CI]` OBS-5 |
| No se envían a un proveedor más datos personales que los que la regla necesita | Minimización de datos (hoy se envían los nombres de los titulares: ver la guía de sugerencias) | `[REVISIÓN]` |

## 4. Workers y batches

| Convención | Por qué | Quién |
|---|---|---|
| La petición HTTP solo registra y responde `202`; lo lento va a un worker | El cliente no espera al modelo | `[CI]` TRF-1 |
| El worker **reclama** con versión optimista antes de trabajar | Dos instancias nunca procesan lo mismo | `[CI]` TRF-4 |
| Concurrencia acotada por configuración (`transfer.screening.concurrency`), con hilos virtuales | Los hilos son baratos; las cuotas del proveedor y el pool de BD no | `[REVISIÓN]` |
| Cada unidad de trabajo falla sola y **cerrada**: retenida, nunca aprobada | Un error no puede mover dinero | `[CI]` TRF-4, SCR-1, SCR-4 |
| Un batch procesa en *chunks*, una transacción por chunk; se registra después del commit | Un chunk fallido no arrastra a los demás ni miente en el log | `[CI]` TRF-5, OBS-1 |
| Todo lo registrado mientras se evalúa una transferencia lleva su `transferId` (MDC) | Se correlaciona el costo y el error con la transferencia | `[CI]` OBS-3 |
| Pendiente: lease con vencimiento para lo que quede en `SCREENING` si el proceso muere | Hoy queda atascado | `[REVISIÓN]` spec, fuera de alcance |

## 4b. Programación reactiva (Flux y Mono, ADR 0014)

| Convención | Por qué | Quién |
|---|---|---|
| `Flux` y `Mono` solo en `infrastructure` (adaptadores de entrega); nunca en `domain` ni en `application` | Reactor es un mecanismo de entrega, como HTTP o JSON | `[CI]` ARC-1, ARC-2 |
| `Mono` = una respuesta que llega después (long poll); `Flux` = una secuencia en el tiempo (SSE) | Elegir el tipo por la forma del dato, no por moda | `[REVISIÓN]` |
| Nada bloqueante en los hilos de Reactor: JDBC y servicios van en `Mono.fromCallable(...).subscribeOn(Schedulers.boundedElastic())` | Bloquear el scheduler `parallel` congela todos los streams | `[REVISIÓN]` |
| Todo stream termina solo: `takeUntil` (estado final) **y** `take(Duration)` (tope de configuración) | Un stream sin fin es una conexión filtrada | `[CI]` STR-1 |
| `concatMap` para trabajo secuencial por stream; `onBackpressureDrop` en ticks de `interval` | Una base lenta no acumula una cola | `[REVISIÓN]` |
| Permisos y titularidad se verifican **antes** de devolver el `Flux` | Un ajeno recibe `404`, no un stream que falla a mitad | `[CI]` STR-3 |
| Se prueba con `StepVerifier` (sin `block()` en el código de producción) | El tiempo y el orden de los eventos son parte del contrato | `[CI]` `TransferTimelineTest` |
| Push por el puerto que ya existe (`TransferJournal` decorado), nunca un `publish` suelto en los casos de uso | Se publica solo lo que ya se confirmó (después del commit) | `[REVISIÓN]` ADR 0014 |
| Todo push tiene reconciliación lenta y filtro de versión | Pub/sub entrega a lo más una vez; una lectura tardía no puede retroceder un estado | `[CI]` STR-4 |
| Emitir a un `Sinks.Many` desde varios hilos requiere serializar | Regla 1.3 de Reactive Streams; la prueba de 10 000 seguidores lo detectó | `[CI]` STR-5 |
| El primer evento de un SSE se emite en el hilo de la petición | Emitirlo desde otro hilo compite con Tomcat al escribir cabeceras | `[REVISIÓN]` evidencia `8-reactive.txt` |
| Sin WebFlux ni R2DBC mientras el cuello de botella sea el modelo y no los hilos | Los hilos virtuales ya abaratan el bloqueo (ADR 0008, 0012) | `[REVISIÓN]` ADR 0014 |

## 5. Logs

| Convención | Por qué | Quién |
|---|---|---|
| Hechos de negocio en `journal.*`; señales técnicas en `llm.provider`, `http.access`, `worker.*`, `batch.*` | Se enrutan y retienen por separado (auditoría vs operación) | `[REVISIÓN]` ADR 0010 |
| Mensaje = nombre del evento (`transfer.received`); datos en pares clave-valor | Se busca por evento y se filtra por campo; en JSON son campos | `[REVISIÓN]` |
| Nunca: nombres de titulares, número de cuenta completo, prompts, texto del modelo, claves | Los logs se copian a más sistemas que la base de datos | `[CI]` OBS-2 |
| Lo que viene de fuera (errores de proveedores, nombres de revisores, cabeceras) pasa por `PrivateData.freeText` | Evita inyección de líneas falsas y fuga de secretos | `[CI]` OBS-2 |
| Niveles: `INFO` hechos normales, `WARN` camino fail-closed, `ERROR` un fallo no previsto | Las alertas se basan en el nivel | `[CI]` OBS-5 |
| Lecturas (`GET` correctos) en `DEBUG`; escrituras y errores en `INFO` | El *polling* no tapa los hechos | `[REVISIÓN]` |

## 6. Pruebas

| Tipo | Qué prueba | Convención |
|---|---|---|
| Reactivas | Orden, unicidad, fin y tope de tiempo de un `Flux`/`Mono` | `StepVerifier`; la regla `STR-n` en el nombre del test |
| Unitarias (TDD) | Agregados, políticas, casos de uso con fakes en memoria (`support/Bank`) | Se escribe la prueba roja primero; nombre `regla_frase` (`trf6_aTransferWithoutFunds...`) |
| De negocio (BDD) | Cada regla de la spec, en lenguaje del negocio | El nombre del test es el *Then*; el cuerpo sigue *Given / When / Then* separados por líneas en blanco |
| De arquitectura | Capas, módulos, ciclos | ArchUnit; una regla nueva entra con su id `ARC-n` |
| De contrato | La API publicada | `ApiContractTest`; el contrato se regenera a propósito (`-Dopenapi.update=true`) y se revisa el diff |
| Con contenedores | Adaptadores reales (Redis, Mongo, pgvector) | Testcontainers; se omiten sin Docker y CI sí tiene Docker |
| E2E | Escenarios de la spec por HTTP | Colección Postman por carpetas A–L (`demo/e2e.sh`); cada carpeta dice qué reglas prueba |
| Carga | Capacidad medida, no prometida | `perf/` y ADR 0012; se publica el número y la máquina |

Una regla de la spec sin prueba con su id no está implementada.

## 7. Agentes de código (Claude Code u otros)

| Convención | Por qué | Quién |
|---|---|---|
| El **core** está nombrado: `*/domain/*`, `prompts/`, `policies/`, `checkstyle.xml`, `ArchitectureTest`, `ApiContractTest`, `openapi.json`, `docs/spec`, `docs/adr`, `docs/pdr` | No se protege lo que no se nombra | `[HOOK]` + `CODEOWNERS` |
| El agente edita libremente adaptadores, pruebas nuevas y docs; en el core, se detiene y pide aprobación | Velocidad donde el error es barato, control donde es caro | `[HOOK]` `.claude/hooks/protect-core.js` |
| Un PR que cambia una regla **y** su prueba a la vez se revisa por el dueño | Es la firma de un cambio de comportamiento silencioso | `[REVISIÓN]` `CODEOWNERS` |
| El PR declara: ¿toca el core? ¿qué ids de regla? ¿qué hizo el agente? | La revisión empieza por el riesgo | `[REVISIÓN]` plantilla de PR |
| El agente corre `./mvnw verify` antes de proponer | No se revisa lo que no compila | `[CI]` CI |

## 8. Seguridad de la API (ADR 0013)

| Convención | Por qué | Quién |
|---|---|---|
| Todo endpoint nuevo exige token; lo público se lista explícitamente en `SecurityConfiguration` | Lo que no se nombra queda cerrado (`denyAll`) | `[CI]` SEC-1 |
| Cada endpoint nuevo declara su rol en `SecurityConfiguration` y su regla de titularidad en el caso de uso | Rol y titularidad son dos controles distintos | `[CI]` SEC-2, SEC-3 |
| La identidad de quien actúa sale del token (`Caller`), nunca del cuerpo de la petición | El cuerpo lo escribe el cliente | `[CI]` SEC-4 |
| El dominio no conoce al proveedor de identidad; `Caller` y `Role` viven en `application` | Cambiar Keycloak por otro IdP es un adaptador | `[CI]` ARC-1, ARC-2 |
| Leer algo ajeno responde `404`; usar algo ajeno, `403` | No revelar qué existe | `[CI]` SEC-3 |
| Nunca registrar el token ni sus claims personales; sí el evento, la ruta y la razón | Un token en un log es una credencial filtrada | `[REVISIÓN]` |

## 9. Skills (instrucciones reutilizables para agentes)

| Convención | Por qué |
|---|---|
| Una skill por tarea repetible del equipo (`.claude/skills/<tarea>/SKILL.md`), no por persona | Se versiona y se revisa como código |
| Frontmatter con `name` y una `description` que diga **cuándo** usarla | El agente la elige por la descripción |
| Pasos que terminan en una verificación (`./mvnw verify`, un test con id) | Una skill sin verificación produce código plausible, no correcto |
| La skill dice qué archivos **no** debe tocar | Refuerza la frontera del core |
| Ejemplo: [`add-llm-provider`](../.claude/skills/add-llm-provider/SKILL.md) | |

## 10. Commits

| Convención | Por qué |
|---|---|
| Conventional Commits: `tipo(ámbito): resumen` (`feat`, `fix`, `docs`, `refactor`, `test`, `perf`, `chore`) | El historial se lee y se filtra por tipo |
| Asunto en inglés, imperativo, sin punto final, de 72 caracteres o menos | Cabe en `git log --oneline` y en la interfaz de GitHub |
| Cuerpo opcional: de 2 a 5 viñetas cortas con **qué** cambió; el porqué largo va al ADR | Corto, pero refleja el cambio |
| Sin `Co-Authored-By` ni firmas de herramientas; el autor es quien hace el commit y responde por él | Un agente es una herramienta, no un coautor |

## 11. Revisión de pull requests

Orden de lectura para quien revisa:

1. ¿CI en verde? Si no, no se revisa.
2. ¿Toca el core? (`git diff --stat origin/main -- '*/domain/*' '*/prompts/*' '*/policies/*' docs/spec docs/adr`)
3. ¿Cambia alguna prueba existente? Si cambia una regla y su prueba, ¿lo pide la spec o un ADR?
4. ¿Cambia `openapi.json`? Es un cambio de contrato: ¿es compatible hacia atrás?
5. ¿Cambia un prompt? Debe subir su versión y su PDR.
6. ¿Logs nuevos? Sin datos privados, con evento y nivel correctos.
7. Recién entonces: nombres, legibilidad, diseño.