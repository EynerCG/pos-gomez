# ADR-010: Código, base de datos y API en inglés

**Estado:** aceptada (2026-12-02), por decisión del usuario.

## Decisión

| Qué | Idioma |
|---|---|
| Código (paquetes, clases, métodos, variables) y sus comentarios | Inglés |
| Base de datos (esquema `pos`, tablas, columnas) | Inglés |
| API (rutas, campos JSON, cabeceras, variables de entorno) | Inglés |
| Mensajes que ve el usuario (errores, textos de la auditoría) | Español |
| Documentos (ADR, especificación, plan, README, glosario) | Español |

- **Paquete base:** `co.posgomez`. El anterior, `co.joyeriapos`, hablaba de joyería.
- **Módulos Maven:** `domain`, `application`, `persistence`, `api`, `server`, `local`.
- **Glosario:** en `docs/glosario.md` está la equivalencia de cada término del negocio. Todo término nuevo se agrega ahí antes de usarlo en el código.

## Consecuencias

- **Migraciones rehechas:** como todavía no había datos reales, se reescribieron desde cero.
  - El esquema pasó de `joyeria` a `pos`.
  - La base local de la caja pasó de `caja.db` a `pos.db`.
  - Las bases de desarrollo anteriores quedan sin usar y se pueden borrar a mano.
- **Código viejo eliminado:** en el mismo cambio se quitó el código de la fase 0 para joyería (piezas, ventas, tarifa por metal y su cola de salida), que el plan ya preveía quitar en el hito 4. La cola de salida se reconstruye para las compras (ADR-003).
- **El frontend quedó desactualizado:** usa las rutas viejas en español. Se rehace después del backend.
