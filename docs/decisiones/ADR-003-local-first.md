# ADR-003: Local-first con cola de salida

**Estado:** aceptada (2026-12-01)

**Decisión:** cada caja corre la misma app Spring con perfil local y SQLite. Lo que se hace en la caja (compras y retroventas desde el hito 4) se guarda localmente y en una cola de salida (*outbox*) en la misma transacción. Un ciclo cada 10 s baja la organización y las tarifas (`GET /api/sync/organization`, `GET /api/sync/rates`) y sube la cola.

**Nota (2026-12-02):** la primera versión de la cola (ventas de piezas de joyería) se eliminó junto con ese código. Se reconstruye para las compras en el hito 4 con las mismas reglas.

**Reglas:** UUID v7 generados en el dispositivo; clave de idempotencia por operación; la nube conserva el precio congelado en la caja; los conflictos (por ejemplo, un contrato tocado en dos cajas) quedan marcados para revisión y nunca se pierden datos de la caja.

**Pendiente:** bajar por cursor (solo cambios) y solo el inventario de la sede; GraalVM nativo + Tauri.
