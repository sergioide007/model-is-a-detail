---
paths:
  - "**/domain/**/*.java"
  - "**/application/**/*.java"
---

# Regla de Aislamiento del Núcleo (Domain & Application)

Todo archivo dentro de `domain` o `application` debe permanecer 100% aislado de infraestructura, frameworks y SDKs externos:

1. **Capa `domain`:**
   - Solo puede importar clases de `..domain..` y del JDK estándar (`java.*`).
   - Prohibido importar `application`, `infrastructure`, Spring (`org.springframework.*`), Jackson (`tools.jackson.*` / `com.fasterxml.jackson.*`), Reactor o SDKs de proveedores LLM.

2. **Capa `application`:**
   - Solo puede importar clases de `..domain..`, `..application..` y del JDK estándar (`java.*`).
   - La comunicación con el exterior (LLMs, herramientas MCP, persistencia, observabilidad) debe definirse únicamente mediante puertos en `application/ports/out`.

3. **Verificación obligatoria:**
   - Ejecutar `CoreIsCleanTest` y `ArchitectureTest` antes de aprobar cualquier cambio en estas rutas.
