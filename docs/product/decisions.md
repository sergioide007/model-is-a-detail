# Decisiones de producto

Una decisión de producto dice **qué experiencia y qué riesgo acepta el negocio**. Una
decisión de arquitectura (ADR) dice **cómo** se construye. Separarlas evita que una
restricción técnica se disfrace de regla de negocio y al revés.

Formato: decisión · por qué · qué se sacrifica · quién puede cambiarla · dónde vive.

---

## PD-1 · La transferencia se acepta al instante y se evalúa después

- **Decisión**: el cliente recibe `202 Accepted` en milisegundos; la evaluación ocurre en segundo plano.
- **Por qué**: el cliente no debe esperar a un modelo que tarda segundos y puede fallar.
- **Se sacrifica**: el cliente no sabe en el momento si la transferencia saldrá; necesita consultar el estado.
- **Dueño**: Producto. **Dónde**: TRF-1, ADR 0008.

## PD-2 · Ante la duda, retener; nunca rechazar por el modelo

- **Decisión**: el modelo solo puede llevar a `APPROVED` o `HELD`. `REJECTED` solo lo producen reglas (sin fondos) o una persona.
- **Por qué**: un falso rechazo daña al cliente y un falso aprobado daña al banco. Retener deja la decisión cara a una persona.
- **Se sacrifica**: más casos en la cola de revisión humana cuando el modelo falla.
- **Dueño**: Cumplimiento. **Dónde**: SCR-1, SCR-2, SCR-4, TRF-6, TRF-7.

## PD-3 · Montos altos siempre pasan por una persona

- **Decisión**: desde 10 000 PEN (configurable) la transferencia queda retenida aunque el modelo la vea limpia.
- **Por qué**: el costo de un error crece con el monto; el regulador espera revisión humana.
- **Se sacrifica**: tiempo de liquidación para montos altos.
- **Dueño**: Cumplimiento. **Dónde**: SCR-3, `screening.review-threshold`.

## PD-4 · Quien libera o rechaza tiene nombre

- **Decisión**: liberar o rechazar exige el nombre del revisor y queda en la razón y en el log (`decidedBy`).
- **Por qué**: trazabilidad y segregación de funciones.
- **Se sacrifica**: nada desde ADR 0013: el revisor es el analista autenticado del token; lo que diga el cuerpo de la petición se ignora (SEC-4).
- **Dueño**: Cumplimiento + Seguridad. **Dónde**: TRF-7, OBS-1, SEC-4.

## PD-10 · Un cliente solo opera y ve sus propias cuentas

- **Decisión**: transferir desde una cuenta ajena se rechaza (`403`); consultar una transferencia o cuenta ajena responde `404`, como si no existiera.
- **Por qué**: el acceso a objetos ajenos es la falla número uno de las APIs (OWASP API #1); responder `404` evita revelar qué cuentas existen.
- **Se sacrifica**: el soporte no puede usar el token de un cliente para ver otra cuenta; usa el rol de analista.
- **Dueño**: Seguridad + Producto. **Dónde**: SEC-3, ADR 0013.

## PD-5 · La liquidación es por lotes

- **Decisión**: el dinero se mueve en un batch (23:00 o bajo demanda), no en línea.
- **Por qué**: atomicidad por lote, menor contención de cuentas y conciliación sencilla.
- **Se sacrifica**: inmediatez. Un producto de pagos inmediatos necesitaría otra decisión.
- **Dueño**: Operaciones. **Dónde**: TRF-5, ADR 0008.

## PD-6 · El gasto en IA tiene techo mensual

- **Decisión**: presupuesto mensual (20 USD en la demo); desde el 80 % se usa el modelo más barato y al 100 % no se llama a ninguno y se retiene.
- **Por qué**: el costo de la IA es variable y puede dispararse; el negocio fija el techo, no el proveedor.
- **Se sacrifica**: calidad de la evaluación al final del mes; más retenciones si se agota.
- **Dueño**: Finanzas. **Dónde**: USE-2..4, ADR 0005.

## PD-7 · La calidad del modelo sube con el monto

- **Decisión**: `FAST` bajo 1 000 PEN, `BALANCED` hasta 10 000, `QUALITY` desde ahí.
- **Por qué**: pagar más solo donde el riesgo lo justifica.
- **Dueño**: Producto + Finanzas. **Dónde**: SCR-5.

## PD-8 · Los datos de clientes no salen en los logs

- **Decisión**: los logs llevan cuentas enmascaradas y códigos, nunca nombres, prompts ni texto del modelo.
- **Por qué**: los logs se copian a más sistemas y personas que la base de datos.
- **Se sacrifica**: depurar un caso exige consultar la API de screening, con sus controles.
- **Dueño**: Seguridad / Protección de datos. **Dónde**: OBS-2, ADR 0010.

## PD-9 · Pendiente de decidir: qué datos personales recibe el proveedor del modelo

- **Situación hoy**: el prompt incluye los nombres de los titulares.
- **Opciones**: (a) enviar nombres, si el contrato con el proveedor lo permite; (b) enviar un tipo de titular (persona, empresa) y un identificador seudónimo; (c) evaluar en un modelo dentro del perímetro (Ollama u otro self-hosted).
- **Recomendación**: (b) por defecto y (c) cuando haya volumen. Cambia el prompt (nueva versión y PDR).
- **Dueño**: Protección de datos + Producto.
