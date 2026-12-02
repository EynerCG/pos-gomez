# ADR-003: Local-first con cola de salida

**Estado:** aceptada (2026-12-01)

**Decisión:** cada caja corre la misma app Spring con perfil local y SQLite. Lo que se hace en la caja (compras y retroventas desde el hito 4) se guarda localmente y en una cola de salida (*outbox*) en la misma transacción. Un ciclo cada 10 s baja la organización y las tarifas (`GET /api/sync/organization`, `GET /api/sync/rates`) y sube la cola.

**Nota (2026-12-02):** la primera versión de la cola (ventas de piezas de joyería) se eliminó junto con ese código. Se reconstruye para las compras en el hito 4 con las mismas reglas.

**Reglas:** UUID v7 generados en el dispositivo; clave de idempotencia por operación; la nube conserva el precio congelado en la caja; los conflictos (por ejemplo, un contrato tocado en dos cajas) quedan marcados para revisión y nunca se pierden datos de la caja.

**Pendiente:** bajar por cursor (solo cambios) y solo el inventario de la sede; GraalVM nativo + Tauri.

## Sincronización completa (hito 10, 2026-12-02)
- **Registro de cambios en la nube (`change_feed`):** todo lo que se guarda en la nube, sea hecho en la web o subido por una caja, recibe un número que siempre crece.
- **Cursor de la caja:** cada caja guarda el último número que aplicó (`station_identity.change_cursor`). En cada ciclo pide `GET /api/sync/changes?after=<cursor>` y recibe solo lo nuevo de su sede, más los datos de toda la empresa como los vendedores. Lo que hizo ella misma no le vuelve.
- **Lo bajado no se vuelve a subir:** lo que llega de otras cajas se guarda sin pasar por la cola de salida.
- **Conflictos:** la nube responde qué aceptó y qué rechazó, con el motivo.
  - Ejemplo: dos cajas sin conexión meten la misma pieza en lotes distintos. Gana el primero que llega; el segundo y sus movimientos de kardex se rechazan.
  - Lo rechazado no bloquea la cola: queda marcado y visible en `GET /api/sync/status` (`rejectedChanges`) para que una persona lo revise.
- **Vendedores duplicados:** si dos cajas registran a la misma persona sin conexión, quedan dos registros. La búsqueda por documento siempre devuelve el más antiguo, así que en la práctica se reutiliza uno solo. Unificarlos queda pendiente (el hito 3 salió del alcance).
