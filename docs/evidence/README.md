# Evidencias

Cada afirmación de la charla tiene aquí su prueba: qué se afirma, con qué se demuestra y
cómo reproducirlo. Si una evidencia no se puede regenerar con un comando, no cuenta.

- Instantánea versionada: [`2026-11-11/`](2026-11-11/) (Windows 11, i7-10850H, 32 GB, JDK 25, Docker Desktop).
- Contenedores: [`2026-11-15/`](2026-11-15/) (Docker Desktop 29.9.3, cgroup v2): `1-container-768.txt`
  (lo que detecta la JVM, heap contra working set en reposo y con carga) y `2-container-256-oomkilled.txt`
  (OOMKilled con el heap al 35 %, tras `runtime.memory_pressure`). Reproducir: `demo/container.sh 768m`
  + `demo/live.sh memory 35` + `demo/load.sh 20 64`. Ver ADR 0015.
  `3-swagger-rehearsal.txt`: los 7 pasos de Swagger contra la app real, 35 de 35 promesas (`demo/rehearse.sh`).
  `4-real-gemini.txt`: una llamada real a Gemini por la suite e2e (3,7 s, 248 + 49 tokens).
- Regenerar todo (unos 7 minutos, ninguna llamada a un modelo real):
  `cd java && demo/evidence.sh ../docs/evidence/$(date +%F) --load`

| Archivo | Contenido |
|---|---|
| `1-build.txt` | `./mvnw verify`: resultado y pruebas por clase |
| `2-e2e.txt` | Los 6 escenarios Postman/newman y sus aserciones |
| `3-log-sample.txt` | Líneas reales de los journals y los `WARN` de los caminos fail-closed |
| `4-privacy-scan.txt` | Búsqueda de nombres, cuentas completas, claves y prompts en todos los logs de la app |
| `5-architecture-violation.txt` | ARC-1 fallando sobre una clase de dominio que importa Spring, y el build verde al quitarla |
| `6-load.txt` | Prueba de carga del ingreso (autocannon, 20 s, 64 conexiones) |
| `8-reactive.txt` | `Flux` por SSE y `Mono` contra la app real; push con 5 000 y 10 000 clientes (memoria y Redis), latencia y lecturas a la base |
| `7-security.txt` | Keycloak real: `live.sh attack`, sus líneas de log, el revisor tomado del token, e2e y carga con tokens de Keycloak |

---

## Afirmación → evidencia

| # | Lo que se afirma en la charla | Evidencia | Cómo verlo en vivo |
|---|---|---|---|
| 1 | **El modelo es un detalle**: cambiar de proveedor es configuración | El mismo e2e en verde con `fake`, `ollama`, `gemini` y `nvidia` (spec, "Verified") | `demo/run-app.sh gemini` y luego `demo/run-app.sh ollama` |
| 2 | **El modelo nunca decide sobre el dinero** | Escenarios H, I, J y K: proveedor caído, el modelo marca sospecha, respuesta rota, presupuesto agotado → `HELD` (`2-e2e.txt`) | `demo/run-app.sh fake-down` + `demo/live.sh request 500` |
| 3 | **La arquitectura la hace cumplir el build, no la buena voluntad** | `5-architecture-violation.txt` | `demo/violation.sh plant`, `run`, `undo` |
| 4 | **Los métodos de 10 líneas se hacen cumplir** | Checkstyle rechazó `settleChunkAtomically` (11 líneas) al escribir esta versión; se dividió | `./mvnw validate` |
| 5 | **Cada decisión es trazable** | `screening.decided` con `ground`, prompt, cláusulas y proveedor (`3-log-sample.txt`); `GET /screenings/{id}` | `demo/live.sh why` |
| 6 | **Los logs no exponen datos de clientes** | `4-privacy-scan.txt` (0 coincidencias); `ObservabilityHttpTest.obs2_*` recorre una transferencia completa | `demo/live.sh request 500` y mirar la terminal A |
| 7 | **El costo tiene techo** | Escenario K y `JournalTest.obs5_*` (degradación al 80 %, denegación al 100 %) | `demo/run-app.sh fake --usage.monthly-budget-usd=0` |
| 8 | **La API no cambia por accidente** | `ApiContractTest`: el contrato versionado se compara con el generado | Editar `docs/api/openapi.json` y correr `./mvnw verify` |
| 9 | **El ingreso es rápido y la evaluación es otra escala** | `6-load.txt` y ADR 0012: unas 3 000 req/s de ingreso en una laptop, unas 14 evaluaciones/s por configuración | `demo/load.sh 20 64` con la app arriba |
| 10 | **Un agente no puede cambiar el core sin que una persona lo sepa** | Hook `.claude/hooks/protect-core.js`, `CODEOWNERS`, pruebas con id de regla (ADR 0011) | Pedirle a Claude Code que edite `ScreeningPolicy.java`: pide aprobación |
| 11 | **Solo quien debe, y solo sobre lo suyo**: OAuth2 con Keycloak, roles y titularidad | `7-security.txt`; `SecurityHttpTest` (14 casos); carpeta Postman M; e2e completo con tokens de Keycloak (152 aserciones) | `demo/live.sh attack` |
| 12 | **La seguridad no cuesta latencia**: el token se valida localmente | Carga con token de Keycloak: 3 773 req/s, p99 199 ms, dentro del rango sin autenticación | `ISSUER=keycloak demo/load.sh 20 64` |
| 13 | **El cliente se entera sin sondear, y el núcleo no cambió**: `Flux`/`Mono` solo en el borde | `8-reactive.txt` (10 000/10 000 por Redis, p99 230 ms); `TransferTimelineTest` (8, `StepVerifier`); `LocalTransferFeedTest` (10 000 suscriptores); `RedisTransferFeedContainerTest` y `RedisFeedHttpContainerTest` (entre instancias); ArchUnit en verde | `demo/live.sh stream`, `demo/followers.sh` |

## Lo que estas evidencias **no** prueban

- Capacidad en producción: no hubo carga sobre PostgreSQL ni Redis reales, ni en servidores.
- Calidad del modelo: el fake prueba las reglas, no si un modelo real acierta.
- Seguridad avanzada: no hay tokens ligados al cliente (DPoP/mTLS), MFA de step-up ni cuatro ojos (ADR 0013).
- CI en GitHub: el workflow existe y su equivalente local pasa, pero nunca corrió allí.
