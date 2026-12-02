# ADR-007: Arranque rápido con jar extraído y caché AOT de Java

**Estado:** aceptada (2026-12-01)

**Contexto:** en el PC de desarrollo se había reportado que Spring tardaba unos 40 s en arrancar. La medición del hito 0, ya con el disco y las clases en caché del sistema, dio:

| Arranque (PC de desarrollo, JDK 26) | Tiempo |
|---|---|
| Nube (`servidor`), log "Started" | 13,2 s |
| Caja (`local`), log "Started" | 14,6 s |
| Caja, proceso completo hasta cargar el contexto | ~17,7 s |
| Caja, jar extraído sin caché | ~13,6–16,6 s |
| **Caja, jar extraído + caché AOT** | **~6,1–6,6 s** |

Los 40 s anteriores fueron un primer arranque en frío: disco, antivirus revisando el jar y JIT sin calentar. No es un problema de configuración.
Para la nube, en el desglose del log, la mayor parte del tiempo se va en Hibernate (~3,5 s), en levantar el contexto y Tomcat (~4,5 s) y en la JVM.

**Decisión:**
- La caja se distribuye **extraída** (`java -Djarmode=tools -jar … extract`) y con una **caché AOT** de Java 26 (`-XX:AOTCacheOutput` en un arranque de entrenamiento con `spring.context.exit=onRefresh`; luego `-XX:AOTCache`).
- El script es `backend/scripts/preparar-arranque-rapido.ps1`.
- GraalVM nativo sigue siendo la meta para el instalador Tauri (ADR-003). Esta medida sirve mientras tanto y no cambia el código.

**Consecuencias:**
- Arranque de la caja casi 3 veces más rápido sin tocar la aplicación.
- La caché depende de la versión exacta del JDK y del jar. Hay que regenerarla en cada versión que se entregue; lo hará el instalador.
- **Nube:** el entrenamiento necesita la base de datos, así que en el Dockerfile de Render se hará en un paso aparte, cuando el arranque en frío de Render importe. Por ahora no se aplica.
