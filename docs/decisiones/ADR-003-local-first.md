# ADR-003: Local-first con cola de salida

**Estado:** aceptada (2026-12-01)

**Decisión:** cada caja corre la misma app Spring con perfil local y SQLite. Las ventas se guardan localmente y en `cola_salida` en la misma transacción; un ciclo cada 10 s sube la cola (`POST /api/sync/ventas`) y luego baja el catálogo (`GET /api/sync/catalogo`).

**Reglas:** UUID v7 generados en el dispositivo; clave de idempotencia por venta; la nube conserva el precio congelado en la caja; si la pieza ya estaba vendida, la venta queda en `CONFLICTO` para revisión; las piezas con ventas sin subir no se sobrescriben al bajar.

**Pendiente:** bajar por cursor (solo cambios) y solo el inventario de la sede; GraalVM nativo + Tauri.
