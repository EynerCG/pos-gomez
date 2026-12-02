# ADR-009: Controles automáticos de calidad

**Estado:** aceptada (2026-12-02)

**Decisión:** `mvn verify` corre, en local y en CI, todos estos controles. Si uno falla, el build falla.

| Control | Herramienta | Qué exige |
|---|---|---|
| Pruebas | JUnit 5, AssertJ, Testcontainers | Unitarias del dominio y de los casos de uso (con repositorios en memoria), e integración contra PostgreSQL real y SQLite. |
| Cobertura | JaCoCo 0.8.16 | Mínimo **70 % de líneas** por módulo con pruebas propias. Hay un informe que suma todos los módulos en `servidor/target/site/jacoco-aggregate/`. |
| Arquitectura | ArchUnit 1.5.1 (`ArquitecturaTest`) | El dominio no depende de Spring, Jakarta, Hibernate ni Jackson. Los casos de uso no conocen adaptadores. La persistencia no depende de la web. Los paquetes del dominio no tienen ciclos. |
| Análisis estático | SpotBugs 4.10.5 (esfuerzo máximo, umbral medio) | Cero hallazgos. Las exclusiones justificadas están en `backend/calidad/spotbugs-excluir.xml`. |
| Formato | Spotless 3.12.0 | Sin imports sin usar, sin espacios sobrantes y con salto de línea al final. Se corrige con `mvn spotless:apply`. |

**Medición del 2026-12-02:** 55 pruebas; 91 % de cobertura total.

| Módulo | Cobertura |
|---|---|
| dominio | 76 % |
| aplicacion | 87 % |
| servidor | 85 % |
| local | 45 % |

Al activar SpotBugs encontró 2 errores reales, ya corregidos:
- un token sin rol causaba un error interno en vez de 401,
- se creaba un generador aleatorio en cada uso.

**Deuda registrada:**
- **La caja (`local`) tiene un mínimo de 40 %:** el ciclo de sincronización con la nube no tiene pruebas con una nube simulada. Se sube a 70 % en el hito 10.
- **El código viejo de joyería** (`piezas`, `ventas`, tarifa por metal base) se elimina en el hito 4.
- **El CI nunca ha corrido:** el repositorio no está en GitHub.
