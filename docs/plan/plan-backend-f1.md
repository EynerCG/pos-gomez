# Plan del backend — Fase 1 (compraventa de oro)

**Estado:** ✅ fase 1 del backend terminada (2026-12-02). Hitos 0, 1, 2, 4, 6, 7, 9 y 10 hechos. Los hitos 3 (KYC), 5 (retroventa) y 8 (cumplimiento UIAF) quedaron fuera del alcance. Desde el 2026-12-02 el código, la base de datos y la API están en inglés (ADR-010 y `docs/glosario.md`).

## El negocio

- **Qué es:** compraventa de **oro** (solo oro, en sus distintas leyes).
- **A quién le compra:** a **particulares** (joyas, monedas, oro suelto) y a **mineros o barequeros**.
- **Sin préstamos:** la retroventa (préstamo con oro) quedó fuera del alcance (decisión del usuario, 2026-12-02).
- **Qué hace con el oro:** lo **funde en el local** y lo **vende por lotes a una fundidora o C.I.**
- **Qué no hace:** no vende joyas al público. Por eso salen de la fase 1 el POS de vitrina, las etiquetas, los apartados, el taller y el cotizador.

`funcionalidades-backend.md` se escribió para una joyería. En el hito 0 se ajusta a este negocio. Lo que sirve de Jeloda en esa especificación es la matriz de tarifas por ley, el kardex, la fundición y merma, la bóveda y el cumplimiento UIAF/SAGRILAFT.

## Idea central: todo es gramos

Cada operación que mueve oro deja un **movimiento en el kardex**:

| Operación | Efecto en el kardex |
|---|---|
| Compra | entrada |
| Fundición | salida y entrada |
| Venta a la fundidora | salida |
| Ajuste | entrada o salida |

Cada movimiento guarda gramos brutos, ley y **gramos finos**. De ahí salen la bóveda, el cuadre diario y la merma.

## Reglas para todos los hitos

- **Arquitectura:** se mantiene la hexagonal y local-first (ADR-001 a 003). Las reglas viven en `dominio` y se prueban sin base de datos.
- **Tipos portables (ADR-004):** dinero en centavos, peso en miligramos, ley en milésimas, fechas en ms UTC.
- **Migraciones:** una por hito, siempre en pareja: PostgreSQL (nube) y SQLite (caja).
- **Pruebas:** pruebas unitarias del dominio y de integración de cada endpoint. Lo que corre en la caja también se prueba contra SQLite.
- **Sala limpia (ADR-006):** solo se usa la especificación escrita.
- **Cierre de cada hito:** las pruebas pasan y se hace un commit local. No se sube a GitHub hasta que lo pidas.
- **Frontend:** solo se ajusta para que no se rompa. Las pantallas nuevas van después.
- **Normas legales:** lo marcado con ⚖️ hay que confirmarlo con abogado o contador antes de usarlo en producción. Ejemplo: RUCOM.

## Hito 0 — Preparación

1. Commit del esqueleto que ya existe.
2. Ajustar la especificación a compraventa de oro.
3. Medir por qué Spring tarda ~40 s en arrancar y corregirlo si es configuración.
4. Activar Swagger (springdoc) para probar la API.

**Código de la fase 0:** el código de joyería (piezas, ventas, tarifa por metal y su cola de salida) se eliminó el 2026-12-02 (ADR-010). La cola de salida con idempotencia se reconstruye para las compras en el hito 4 (ADR-003).

## Hito 1 — Organización, usuarios y seguridad

- **Empresa → sedes.** Cada sede tiene su caja fuerte o bóveda.
- **Dos roles** (decisión del usuario, 2026-12-01):
  - **Dueño:** el **único** que ve y opera en **todas las sedes**, con reportes consolidados.
  - **Administrador:** asignado a **una sede**. Solo ve y opera lo de esa sede.
- **Regla de alcance:** todo dato pertenece a una sede. Cada consulta de un administrador se filtra por su sede en el backend, no solo en la interfaz. Si pide algo de otra sede, recibe 404 (no 403, para no revelar que existe).
- **Matriz de permisos** (propuesta, por confirmar):

| Acción | Dueño | Administrador |
|---|---|---|
| Comprar, caja y turno | ✅ todas las sedes | ✅ su sede |
| Ajustar precio dentro del rango permitido | ✅ | ✅ |
| Ajustar precio fuera del rango, comprar con tarifa vencida, anular una compra | ✅ | ❌ (pide autorización al dueño) |
| Fundición y venta de lotes a la fundidora | ✅ | ✅ su sede |
| Fijar tarifas por ley | ✅ | ❌ |
| Configuración, sedes, usuarios y cajas | ✅ | ❌ |
| Dashboard y reportes | ✅ consolidado y por sede | ✅ solo su sede |
| Auditoría | ✅ | ❌ |
- **Acceso:** Argon2 para contraseñas, JWT corto y token de renovación por dispositivo, límite de intentos.
- **Dispositivos:** registro de cajas, revocación y consecutivos por dispositivo para el número de comprobante.
- **Auditoría:** quién cambió qué y cuándo. La usan todos los hitos.

**Listo cuando:**
- Ningún endpoint responde sin token.
- Un administrador no puede cambiar tarifas.
- Un administrador no puede ver ni tocar nada de otra sede, aunque cambie el ID en la URL.
- Solo el dueño ve el consolidado de todas las sedes.
- Un dispositivo revocado deja de sincronizar.

## Hito 2 — Tarifas del oro y configuración

- **Leyes de oro:** 24K, 22K, 21K, 18K, 14K, 10K y 9K, con su pureza en milésimas. Se pueden agregar otras.
- **Tarifa de compra por ley:** precio por gramo, vigencia, fuente y responsable. Cada cambio es un registro nuevo, así queda el historial.
  - **Autocálculo desde 24K** con un margen configurable. Un 0% es válido.
- **Referencias del día:** precio internacional en USD por onza y TRM, para calcular el precio por gramo fino. Se consultan solas (gold-api.com, GoldAPI.io opcional y TRM de datos.gov.co) o se escriben a mano; el dueño decide cuándo aplicar las tarifas.
- **Configuración:**
  - **redondeo** (decisión del usuario, 2026-12-01): siempre se calcula, guarda y muestra el **precio exacto**. Aparte, se configura cómo redondear para cobrar:
    - **modo:** sin redondeo, hacia abajo o hacia arriba;
    - **múltiplo:** por ejemplo $50, $100 o $1.000;
    - por separado para la **tarifa por gramo** y para el **total de la compra**.
    - Cada compra guarda el valor exacto, el redondeado y la diferencia, para el cuadre de caja.
  - merma tolerada de fundición,
  - antigüedad máxima de la tarifa sin conexión,
  - datos de la empresa para los comprobantes.
- **Aviso de tarifa vieja** en la caja.

**Listo cuando:** se carga la tarifa desde el 24K, se ve el historial y la caja avisa si la tarifa está vencida.

## Hito 4 — Compra de oro y kardex

- **Vendedor básico:** tipo y número de documento, nombres, celular y autorización de datos (Ley 1581). Se crea desde la misma compra y se reutiliza si ya existe ⚖️.
- **Contrato de compra:**
  - vendedor y una o varias **líneas**,
  - cada línea con descripción (anillo, cadena, oro de mina…), ley declarada, **peso bruto**, descuento por piedras o impurezas, **peso neto**, **gramos finos**, precio por gramo y valor,
  - fotos de lo comprado.
- **Precio:** se toma de la tarifa vigente. El administrador puede ajustarlo dentro de un rango; fuera de ese rango necesita autorización del dueño.
- **Pago: solo en efectivo** (decisión del usuario, 2026-12-02). Sale de la caja del turno. Cada compra tiene comprobante numerado (80 mm y A4). Transferencias y Nequi llegan en una actualización posterior (ver fase 3).
- **Kardex:** registro de movimientos de gramos (brutos y finos, ley, sede, origen y documento). Toda compra deja su movimiento de entrada.
- **Estado del oro comprado:** en bóveda → en fundición → en lote → vendido.
- **Sin conexión:** funciona en la caja, con cola de salida (*outbox*), UUID v7 e idempotencia (ADR-003).
- **Anulación:** con motivo y permiso. Revierte el kardex y la caja.

**Listo cuando:**
- Se compra sin conexión y al sincronizar no hay duplicados.
- El saldo del kardex coincide con el oro en bóveda.

✅ Hecho el 2026-12-02: compra en efectivo con vendedor básico, líneas con peso bruto, descuento, peso neto y gramos finos, ajuste de precio con permisos, tarifa vencida solo con el dueño, comprobante `PREFIJO-000001`, kardex, bóveda, anulación y subida desde la caja por la cola de salida. Pendiente para más adelante: fotos de lo comprado (Supabase Storage).

## Hito 5 — Retroventa (préstamo con oro)

> **Fuera del alcance** (decisión del usuario, 2026-12-02): el negocio no hará retroventa (préstamo con oro). Si más adelante se necesita, se planea como un módulo aparte.

## Hito 6 — Caja y turnos

- **Cajas por sede:** en la fase 1, solo efectivo. El modelo deja espacio para agregar después bancos y Nequi sin rehacer el turno.
- **Turno:** apertura con base, compras (egresos), entradas y salidas manuales y cierre con **arqueo** y diferencia.
- **Fondeo:** traslados entre cajas, por ejemplo una consignación del banco a la caja.

Este hito se construye junto con el 4, porque la compra necesita un turno abierto. Se separa para revisarlo aparte.

**Listo cuando:** se abre turno, se compra, se anula una compra, se registra una salida manual y el arqueo cuadra. ✅ Hecho el 2026-12-02.

## Hito 7 — Fundición y venta a la fundidora o C.I.

- **Lote de crisol:**
  - eliges las compras que entran al crisol,
  - se registran los **gramos de entrada** y la **granalla o barra obtenida**,
  - se calcula la merma % y se alerta si supera la tolerancia.
- **Ley:** el lote guarda la ley estimada y, después, la **ley del ensayo** (laboratorio o la fundidora).
- **Venta del lote a la fundidora o C.I.:**
  - comprador, gramos, ley liquidada, precio por gramo fino, descuentos y valor recibido,
  - soportes: liquidación y factura.
- **Ganancia por lote:** lo que se pagó por el oro que entró contra lo que pagó la fundidora.

**Listo cuando:** un lote muestra merma, ley ensayada y ganancia, y el kardex de la sede queda en cero para ese oro.

✅ Hecho el 2026-12-02. Decisiones de implementación:
- **Flujo del lote:** en crisol → fundido → ensayado (opcional) → vendido. Lleva número propio (`PREFIJO-L000001`).
- **Al armar el lote**, las piezas salen de la bóveda y del kardex (movimiento `SMELTING`). Una compra que ya está en un lote no se puede anular.
- **La granalla** queda registrada en el lote, no en el kardex por ley, porque mezcla leyes. Su ley real es la del ensayo.
- **La venta a la fundidora** registra lo recibido, pero no entra al turno de efectivo, porque normalmente se paga por banco. La caja de bancos llega con la fase 3.

## Hito 8 — Cumplimiento (UIAF / SAGRILAFT)

> **Fuera del alcance** (decisión del usuario, 2026-12-02): no se construyen alertas ni reportes de cumplimiento UIAF/SAGRILAFT en el sistema.

## Hito 9 — Dashboard básico

- Oro comprado hoy: gramos, gramos finos y valor.
- Oro en bóveda por ley.
- Último lote fundido y su merma.
- El dueño ve todas las sedes juntas o una por una. El administrador solo ve la suya.


✅ Hecho el 2026-12-02 (`GET /api/dashboard?branchId=&day=`):
- **Compras del día** (hora de Colombia): número, anuladas aparte, gramos netos, gramos finos y efectivo pagado.
- **Bóveda por ley**, sumando las sedes si el dueño las ve todas.
- **Efectivo esperado** en los turnos abiertos.
- **Último lote**: estado, merma, alerta de tolerancia y ganancia.
- **Alcance:** el dueño ve todas las sedes juntas o una; el administrador solo la suya. En la caja muestra los datos locales.
### Reportes con Excel

✅ Hecho el 2026-12-02 (`GET /api/reports/summary` y `GET /api/reports/export.xlsx`, con `from`, `to` y `branchId`):
- **Compras** línea por línea: fecha, comprobante, sede, estado, vendedor y documento, tipo de oro, piezas, ley, pesos, oro fino, precio de tabla, precio pactado y valor. Las anuladas aparecen, pero no suman.
- **Resumen por ley y tipo de oro**, con totales de gramos, oro fino y efectivo pagado.
- **Turnos** del rango, con base, esperado, contado y diferencia del arqueo.
- **Lotes** del rango, con merma, ley ensayada, valor recibido y ganancia.
- Excel generado con fastexcel (Apache 2.0, liviano), sin cambios en la base de datos.

### Unidades de peso tradicionales

✅ Hecho el 2026-12-02:
- Se puede pesar en gramos, castellanos, tomines, reales u onzas troy. El sistema guarda siempre gramos.
- Equivalencias configurables por el dueño. Por defecto, las del Banco de la República (4,6 g, 0,575 g y 0,287 g).
- Tarifa por castellano y por tomín, simulador por unidad, conversión y desglose ("1 castellano 7 tomines").
- Cada línea de compra congela la unidad y su equivalencia, para que el comprobante no cambie si cambian las equivalencias.

### Seguridad, robustez y funciones pendientes

✅ Hecho el 2026-12-02:
- **Límite de intentos de inicio de sesión por IP:** 20 fallos en 15 minutos bloquean la IP 15 minutos (429 con `Retry-After`).
- **Secreto de la caja protegido** con DPAPI de Windows; las variables de entorno solo sirven para la instalación.
- **Paginación** con `page` y `limit` en las listas largas.
- **Monitoreo:** identificador por solicitud (`X-Request-Id`), errores de las últimas 24 horas, cajas sin sincronizar y tarifas vencidas en `GET /api/monitoring`; archivo de registros rotativo en la caja.
- **Unir vendedores duplicados**, también con compras que llegan después desde cajas sin conexión.
- **Numeración que reinicia cada año**, opcional en la configuración.
- **API propia de precio del oro y TRM:** gold-api.com, GoldAPI.io opcional y datos.gov.co, con mediana, control de diferencias entre fuentes (2 %) y de saltos (15 %). Registra la cotización de referencia, pero no aplica las tarifas: eso lo decide el dueño.
- **No se hizo:** pagos por transferencia y Nequi (por ahora solo efectivo, decisión del usuario).
- **Pendiente:** aplicar tarifas automáticamente desde la cotización automática, y alertas externas (por ejemplo UptimeRobot sobre `/api/monitoring`).

## Hito 10 — Sincronización completa

- **Bajar** solo los cambios (cursor por versión) y solo los datos de la sede.
- **Subir** lo hecho en la caja: compras, movimientos de turno, vendedores y kardex.
- **Conflictos:**
  - el mismo vendedor creado en dos cajas sin conexión,
  - tercero editado en ambos lados,
  - compra hecha con una tarifa vieja.
- **Prueba de punta a punta:** dos cajas sin conexión que luego sincronizan.


✅ Hecho el 2026-12-02 (detalle en ADR-003):
- registro de cambios en la nube y cursor por caja,
- descarga de solo lo nuevo de la sede,
- respuesta de subida con aceptados y rechazados,
- conflictos de lotes visibles sin bloquear la cola,
- prueba de dos cajas en la nube y del ciclo completo de la caja contra una nube simulada.
## Hito 3 — Terceros y debida diligencia (KYC)

> **Fuera del alcance** (decisión del usuario, 2026-12-02): el vendedor se queda con los datos básicos del hito 4 (documento, nombre, celular y autorización de datos). No hay KYC, PEP ni RUCOM en el sistema.

## Orden de construcción

0 → 1 → 2 → (4 + 6) → 7 → 9 → 10 (el 3, el 5 y el 8 quedaron fuera)

## Fuera de la fase 1

- **Fase 2:**
  - factura electrónica o documento soporte DIAN para compras a no obligados ⚖️,
  - consolidado diario con cierre,
- **Fase 3:**
  - **pagos por transferencia y Nequi** bien resueltos: confirmación del pago antes de entregar el comprobante, conciliación con el extracto y evitar pagos dobles,
  - varias empresas (SaaS).
- **Aparte:** instalador de la caja con Tauri y GraalVM.
