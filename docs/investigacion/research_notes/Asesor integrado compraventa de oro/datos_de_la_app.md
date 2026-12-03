# Datos y cálculos que ya existen en pos-gomez para un asesor integrado (basado en reglas)

Investigación de solo lectura del código y de la documentación (2026-12-03). Las fuentes son rutas del repositorio, relativas a `C:\Users\eyner\Documents\pos-gomez\`. Abreviaturas: `domain/` = `backend/domain/src/main/java/co/posgomez/domain/`, `app/` = `backend/application/src/main/java/co/posgomez/application/`, `pg/` = `backend/server/src/main/resources/db/migration/postgresql/`, `sqlite/` = `backend/local/src/main/resources/db/migration/sqlite/`.

## 1. Modelo de dominio: qué campos existen exactamente

### Takeaway
El modelo guarda bien la economía de cada compra: peso bruto, descuento, neto y fino; tarifa contra precio acordado; unidad de peso; tipo de oro; piezas; quién y cuándo. Guarda también el ciclo completo del lote de crisol: entradas con costo, granalla, ensayo y liquidación de la fundidora. Lo que falta es información **de la prueba del oro**: la pureza de cada línea es siempre la de la ley, no se registra cómo se probó y no hay fotos. Tampoco se guarda la cotización de mercado vigente en cada compra.

### Cited Findings
**Compra (`Purchase`)**
- Campos: `id, idempotencyKey, number, branchId, stationId (null = web), shiftId, sellerId, lines, total (Price: exacto + redondeado), rateExpired, status (CONFIRMED|VOIDED), createdBy, createdAt, voidReason, voidedBy, voidedAt`. `paid()` = total redondeado. — `domain/purchase/Purchase.java:23-60`
- Tabla: `purchases` con `exact_cents`, `paid_cents`, `rate_expired`, `created_by`, `created_at_ms`, `void_reason`, `voided_by`, `voided_at_ms`, más índices por sede+fecha y por vendedor. — `pg/V3__purchases.sql`, `pg/V8__merge_sellers_yearly_numbering.sql`
- La compra **no guarda** la cotización (`quote_id`) ni el precio de mercado del momento. Solo guarda la tarifa congelada en cada línea. — `pg/V3__purchases.sql` (tabla `purchases` y `purchase_lines`)

**Línea de compra (`PurchaseLine`)**
- Campos: `id, description, goldType (LOOSE|JEWELRY|MINE), pieces (solo joyas), karatId, karatCode (copiado), purity (congelada), grossGrams, deductionGrams (piedras/impurezas), ratePricePerGram (tarifa redondeada vigente), pricePerGram (precio acordado), weightUnit, unitGrams (congelado)`. — `domain/purchase/PurchaseLine.java:33`
- Cálculos derivados: `netGrams() = bruto − descuento` (`:103`); `fineGrams() = neto × pureza` (`:108`); `value() = neto × precio acordado` (`:113`); `adjustmentPercent() = |acordado − tarifa| × 100 ÷ tarifa`, **siempre positivo**, así que se pierde si el ajuste fue al alza o a la baja (`:118`). — `domain/purchase/PurchaseLine.java`
- La pureza de la línea se toma de la ley (`karat.purity()`) al registrar. El servicio no recibe una pureza por línea, así que no hay pureza medida ni declarada distinta de la ley. — `app/purchase/PurchaseService.java:217-218` (`PurchaseLine.create(..., karat.purity(), ...)`); `LineData` sin campo de pureza en `app/purchase/PurchaseService.java` (record `LineData`)
- Tabla `purchase_lines`: `gross_mg, deduction_mg, rate_price_cents, price_cents, purity_thousandths, karat_code, position, lot_id (null = en bóveda), gold_type, pieces, weight_unit, unit_mg`. — `pg/V3__purchases.sql`, `pg/V4__smelting.sql`, `pg/V6__daily_operations.sql`, `pg/V7__weight_units.sql`
- Unidades de peso: `GRAM, CASTELLANO (4,6 g), TOMIN (0,575 g), REAL (0,287 g), TROY_OUNCE (31,1034768 g)`. Las equivalencias se pueden configurar, salvo la onza. — `domain/common/WeightUnit.java`, `domain/gold/WeightEquivalences.java`
- Tipos: `Grams` con 3 decimales (mg), `Money` con 2 decimales y nunca negativo, `Purity` en milésimas de 1 a 1000. — `domain/common/Grams.java`, `domain/common/Money.java`, `domain/common/Purity.java`

**Vendedor (`Seller`)**
- Campos: `id, documentType (CC|CE|NIT|PASSPORT|PPT), documentNumber (normalizado), name, phone, dataConsent (Ley 1581), createdAt, mergedInto`. — `domain/purchase/Seller.java`; tabla `sellers` en `pg/V3__purchases.sql` + `merged_into` en `pg/V8__merge_sellers_yearly_numbering.sql`
- No hay dirección, municipio, origen del oro (mina o título), ocupación, fecha de nacimiento, foto ni notas. KYC, PEP y RUCOM quedaron fuera del alcance. — `docs/especificacion/funcionalidades-backend.md` §3

**Turno y caja (`Shift`, `CashMovement`)**
- `Shift`: `branchId, stationId, openingCash, openedBy, openedAt, status, expectedCash, countedCash, difference (contado − esperado), closedBy, closedAt`. — `domain/cash/Shift.java`
- `CashMovement`: `shiftId, branchId, type (PURCHASE_PAYMENT, PURCHASE_VOID_RETURN, CASH_IN, CASH_OUT), amount, reference (compra), note, createdBy, createdAt`. No se edita nunca. — `domain/cash/CashMovement.java:18`
- `expectedCash()` = base + movimientos con signo (`:66`). `requireCashFor()` impide pagar si la caja quedaría negativa (`:75`). — `domain/cash/CashMovement.java`
- No hay tipo de movimiento para traslados entre cajas ni para consignaciones con referencia, aunque la especificación los menciona. Las salidas manuales solo se distinguen por la nota en texto libre. — `domain/cash/CashMovement.java`; `docs/especificacion/funcionalidades-backend.md` §6

**Lote de crisol (`SmeltingLot`)**
- Campos: `number, branchId, stationId, inputs, status (IN_CRUCIBLE→SMELTED→ASSAYED→SOLD | CANCELLED), createdBy, createdAt, grainGrams, smeltedAt, assayedPurity, assaySource, sale, notes, cancellation`. — `domain/smelting/SmeltingLot.java:27`
- `Input`: `purchaseLineId, purchaseId, karatId, purity, netGrams, fineGrams, cost`. El costo de la entrada es `l.value()`, es decir el valor exacto de la línea y no lo pagado con redondeo. — `domain/smelting/SmeltingLot.java:52`; `app/smelting/SmeltingService.java` (método `create`)
- `Sale`: `buyer, buyerTaxId, fineGramsSettled, pricePerFineGram, deductions (un solo monto), amountReceived = finos × precio − descuentos, soldAt, soldBy`. — `domain/smelting/SmeltingLot.java:72-87`
- Tablas `smelting_lots` y `smelting_lot_inputs`. — `pg/V4__smelting.sql`, `pg/V6__daily_operations.sql`

**Cotización de referencia (`ReferenceQuote`)**
- Campos: `fineGramPrice, usdPerOunce, trm (las dos null si se escribió el gramo directo), source, quotedAt, responsibleId (null = sistema)`. — `domain/gold/ReferenceQuote.java:20`
- Fórmula: gramo fino = USD/oz × TRM ÷ 31,1034768. — `domain/gold/ReferenceQuote.java:40`
- Tabla `reference_quotes` con índice por fecha, lo que permite una serie histórica. — `pg/V2__gold_rates.sql`

**Tarifa de compra (`BuyRate`) y ley (`Karat`)**
- `BuyRate`: `karatId, pricePerGram (exacto + redondeado), effectiveFrom, source, responsibleId, quoteId (null si es manual), margin (null si es manual)`. Nunca se modifica: el historial completo queda en `buy_rates`. — `domain/gold/BuyRate.java`; `pg/V2__gold_rates.sql`
- `Karat`: `code, name, purity, active, sortOrder`. Leyes sembradas: 24K=999, 22K=916, 21K=875, 18K=750, 14K=585, 10K=417 y 9K=375. — `domain/gold/Karat.java`; `pg/V2__gold_rates.sql`

**Configuración (`Settings`)**
- `rateRounding, totalRounding (modo NONE/DOWN/UP + múltiplo), buyMargin (12 % por defecto), maxRateAge (24 h), maxAdjustment (3 %), smeltingLossTolerance (1,5 %), company, receiptFormat, weightDecimals, weights, yearlyNumbering, updatedAt`. — `domain/gold/Settings.java:26,71`

**Kardex y bóveda (`LedgerMovement`)**
- Campos: `branchId, karatId, purity, grossGrams (en compras = neto), fineGrams, direction IN/OUT, type (PURCHASE, PURCHASE_VOID, SMELTING, SMELTING_CANCEL), documentId, occurredAt`. — `domain/ledger/LedgerMovement.java`
- La bóveda es el saldo del kardex por sede y ley (`Balance`). Las piezas sueltas en bóveda son las líneas con `lot_id` nulo (`VaultItem`). — `app/purchase/PurchasePorts.java:61,79,118,121`
- La granalla y la venta del lote **no** pasan por el kardex. La venta tampoco entra al turno de efectivo, porque se paga por banco. — `docs/plan/plan-backend-f1.md` (decisiones del hito 7)

### Inferences
- Con lo que hay se puede calcular la ganancia estimada de cada línea al comprar (finos × gramo fino de mercado − valor). Basta con tener la cotización vigente; no hace falta capturar datos nuevos.
- Como la pureza de la línea es la de la ley, cualquier alerta de "pureza atípica" hoy solo puede mirar la ley elegida contra el tipo de oro o el vendedor. No hay un valor medido que comparar.

### Gaps
- No se revisaron las entidades JPA una por una. Se asume que reflejan las migraciones, porque la tabla y el dominio coinciden en los campos leídos.

## 2. Cálculos que ya existen

### Takeaway
Ya hay un motor de reglas parcial: el cálculo de tarifas desde la cotización, el vencimiento de la tarifa, el permiso de ajuste según `maxAdjustment` y la validación de la cotización de mercado (mediana, desacuerdo de fuentes, salto). En el panel ya hay un tablero analítico con margen contra mercado, serie diaria, mezcla por ley, tipo de oro y sede, mapa de horas, vendedores nuevos y recurrentes, fundición, antigüedad de bóveda y faltantes de caja. Además hay **alertas por reglas ya escritas en el frontend**.

### Cited Findings
**RateCalculator y RateService**
- Tarifa exacta = gramo fino × pureza × (1 − margen ÷ 100). Después se aplica el redondeo de la tarifa. — `domain/gold/RateCalculator.java:24-35`
- Valor de compra = precio redondeado de la tarifa × gramos, más el redondeo del total. — `domain/gold/RateCalculator.java:41`
- `preview()` calcula las tarifas de todas las leyes activas **sin guardarlas**. `applyAutoCalculation()` las guarda y escribe "Autocálculo margen X %" en la auditoría. Las dos exigen `SET_RATES`. — `app/gold/RateService.java:115-137`
- `current()` marca una tarifa como vencida cuando no existe o cuando su edad pasa de `maxRateAge`. — `app/gold/RateService.java:159-169`
- `quote(karatId, grams)` simula una compra. Se expone en `GET /api/gold/simulate`. — `app/gold/RateService.java:185-193`; `backend/api/src/main/java/co/posgomez/api/gold/GoldQueriesController.java:74`

**MarketPrices (cotización automática)**
- Consulta gold-api.com y GoldAPI.io (esta solo si hay clave) para el USD/oz, y datos.gov.co para la TRM. Corre cada hora de 8 a 18, de lunes a sábado (`cron 0 0 8-18 * * MON-SAT`, hora de Bogotá). — `backend/server/src/main/java/co/posgomez/server/gold/MarketSources.java:58-169`
- Toma la mediana de las fuentes de oro. Rechaza el dato si las fuentes difieren más de 2 % o si el gramo fino saltó más de 15 % contra la última cotización de mercado. Registra la cotización, pero **nunca cambia las tarifas**. — `app/gold/MarketPrices.java` (constantes `MAX_DISAGREEMENT_PERCENT`, `MAX_JUMP_PERCENT`, métodos `check`, `jump`)
- `stale(maxAge)` avisa cuando la cotización es vieja, por ejemplo cuando el servidor estuvo dormido en Render. — `app/gold/MarketPrices.java`

**PurchaseService (reglas al comprar)**
- Una tarifa vencida obliga a tener `AUTHORIZE_EXCEPTIONS`, que solo tiene el dueño. La compra queda marcada con `rateExpired`. — `app/purchase/PurchaseService.java:209,224`
- Cualquier ajuste de precio exige `ADJUST_PRICE_IN_RANGE`. Si el ajuste supera `maxAdjustment`, exige `AUTHORIZE_EXCEPTIONS`. — `app/purchase/PurchaseService.java:273-280`
- No se puede pagar más efectivo del que hay en el turno. — `app/purchase/PurchaseService.java:231`
- Para anular hace falta `AUTHORIZE_EXCEPTIONS` y un motivo. La anulación devuelve el efectivo al turno abierto y saca el oro del kardex. No se puede anular una compra que ya está en un lote. — `app/purchase/PurchaseService.java:295-316`

**AnalyticsService (`GET` del tablero, rango de hasta 366 días)**
- `Kpis`: compras, anuladas, pagado, gramos netos y finos, ticket promedio, **pagado por gramo fino**, **valor de mercado** (finos × gramo fino vigente en el momento de cada compra), **margen** y **margen %**, vendedores, nuevos, recurrentes (ventana de 365 días), **líneas ajustadas** y **ajuste promedio %**, y **compras con tarifa vencida**. Cada KPI se compara con el periodo anterior de igual largo. — `app/dashboard/AnalyticsService.java:84-88,182-205`
- `QuoteBook`: reconstruye el precio de mercado vigente en cada instante con la última cotización anterior. Si no hay ninguna anterior, usa la siguiente. — `app/dashboard/AnalyticsService.java:366-382`
- Serie diaria (`DayPoint`: compras, pagado, finos y precio de mercado del día), mezcla por ley con margen % por ley, mezcla por tipo de oro, mezcla por sede, mapa de día de la semana × hora y los 8 mejores vendedores (con última compra y si es nuevo). — `app/dashboard/AnalyticsService.java:222-298`
- Fundición: lotes por estado, gramos de entrada, granalla, **merma promedio %**, número de lotes con merma sobre la tolerancia, costo vendido, recibido, ganancia y rentabilidad %. — `app/dashboard/AnalyticsService.java:300-319`
- Antigüedad de bóveda en tramos de 0–7, 8–15, 16–30 y más de 30 días, con gramos finos y costo. Solo mira compras de los últimos 365 días; lo más viejo cae en el último tramo. — `app/dashboard/AnalyticsService.java:322-348`
- Caja: turnos abiertos, efectivo esperado, faltantes y sobrantes de los cierres. — `app/dashboard/AnalyticsService.java:350-361`

**DashboardService, ReportService y SmeltingLot**
- `DashboardService`: compras del día, bóveda por ley desde el kardex, efectivo esperado y último lote con merma, alerta de tolerancia y ganancia. — `app/dashboard/DashboardService.java`
- `ReportService`: detalle línea por línea (con vendedor y documento), totales por ley y tipo, turnos con arqueo y lotes. Alimenta el JSON y el Excel. — `app/report/ReportService.java:60-137`
- Merma = entrada neta − granalla, y su porcentaje sobre la entrada **neta**, no sobre la fina. Los finos reales salen de granalla × ley ensayada; sin ensayo se usa la estimación. Ganancia = recibido − costo. — `domain/smelting/SmeltingLot.java:119-160`

**Alertas por reglas que ya existen (frontend)**
- `alertsOf()` produce estas alertas:
  - margen frente al mercado menor que 3 % (peligro);
  - margen que bajó más de 2 puntos frente al periodo anterior;
  - falta de cotización;
  - lotes con merma por encima de la tolerancia;
  - oro con más de 30 días en bóveda;
  - faltantes de caja;
  - compras con tarifa vencida;
  - precios negociados con ajuste promedio de 2 % o más.

  Los umbrales están escritos en el código; no se configuran. — `frontend/src/pages/DashboardPage.tsx:75-104`
- El tablero también calcula la brecha entre el precio pagado por gramo fino y el mercado actual. — `frontend/src/pages/DashboardPage.tsx:233`
- El mostrador (`PurchaseDesk`) calcula en vivo bruto, neto, finos y valor de cada línea y el total redondeado. **No** muestra el valor de mercado, la ganancia estimada ni un aviso de tarifa vencida. — `frontend/src/pages/purchase/draft.ts` (`calcLine`, `roundTotal`); `frontend/src/pages/purchase/PurchaseDesk.tsx`

### Inferences
- El "precio máximo para un margen objetivo" es la fórmula inversa de `RateCalculator.exactPricePerGram`: precio por gramo máximo = gramo fino × pureza × (1 − margen objetivo). Se puede calcular con lo que hay.
- La "sugerencia de tarifa desde el mercado" ya existe en esencia: es `preview()`. Lo que le falta al asesor es explicar el cambio frente a la tarifa actual y avisar cuando la tarifa se aleja del mercado.
- Las reglas de alerta viven en el frontend con umbrales fijos. Un asesor debería moverlas al dominio o la aplicación para que la caja sin conexión y la nube den lo mismo, que es el principio de `RateCalculator`.

### Gaps
- No hay pronóstico de efectivo, ni expectativas de merma por tipo de oro o por ley, ni RFM de vendedores, ni detección de valores atípicos de peso o precio en el backend.

## 3. Quién hace qué: roles, permisos y auditoría

### Takeaway
Solo hay dos roles, OWNER y ADMIN. No existe un rol de cajero o empleado: el "empleado" del mostrador es un ADMIN de una sede. La auditoría registra quién cambió tarifas, quién anuló y quién hizo cada compra. La compra guarda `createdBy`, así que se pueden sacar estadísticas por empleado. Lo que no hay es un campo de auditoría con el detalle del ajuste por línea; ese dato está en la propia línea.

### Cited Findings
- Roles: `OWNER` (todas las sedes) y `ADMIN` (una sede). — `domain/security/Role.java`
- Matriz: OWNER tiene todos los permisos. ADMIN tiene `OPERATE`, `ADJUST_PRICE_IN_RANGE`, `SMELT_AND_SELL_LOTS` y `VIEW_REPORTS`. El dueño se reserva `AUTHORIZE_EXCEPTIONS` (ajustar fuera de rango, comprar con tarifa vencida, anular), `SET_RATES`, `MANAGE_SYSTEM` y `VIEW_AUDIT`. — `domain/security/PermissionMatrix.java`; `domain/security/Permission.java`; `docs/plan/plan-backend-f1.md:55-66`
- `AuditEntry`: `occurredAt, userId (null = sistema), branchId, action, entity, entityId, detail (texto en español)`. Solo se agregan entradas. — `domain/security/AuditEntry.java`; tabla `audit_log` en `pg/V1__security.sql`
- Acciones auditadas:
  - turno y caja: `OPEN_SHIFT`, `CLOSE_SHIFT` (con esperado, contado y diferencia), `CASH_IN` y `CASH_OUT` (como `type.name()`);
  - leyes, cotización y tarifas: `CREATE_KARAT`, `UPDATE_KARAT`, `REGISTER_QUOTE`, `SET_RATE` (precio anterior → nuevo y origen);
  - configuración y numeración: `UPDATE_SETTINGS`, `SET_RECEIPT_NUMBER`, `REPAIR_RECEIPT_NUMBERS`;
  - compras y vendedores: `REGISTER_PURCHASE` (pagado, exacto y si se autorizó tarifa vencida), `VOID_PURCHASE` (motivo), `CREATE_SELLER`, `UPDATE_SELLER`, `MERGE_SELLERS`;
  - lotes: `CREATE_LOT`, `SMELT_LOT`, `ASSAY_LOT`, `SELL_LOT`, `CANCEL_LOT`;
  - organización: acciones de usuarios, sedes y estaciones.

  — `app/cash/ShiftService.java:55,80,91`; `app/gold/RateService.java:63,73,101,152`; `app/purchase/PurchaseService.java:149,176,242,268,313`; `app/smelting/SmeltingService.java`; `app/security/OrganizationService.java`
- `REGISTER_PURCHASE` no deja en el texto de auditoría las líneas ajustadas ni el porcentaje. El dato está en `purchase_lines` (`rate_price_cents` contra `price_cents`) y en `purchases.created_by`. — `app/purchase/PurchaseService.java:242`; `pg/V3__purchases.sql`
- La auditoría que se genera en una caja **no se sube a la nube**. La sincronización solo sube turnos, vendedores, compras, movimientos de caja, kardex y lotes. — `app/ChangeLog.java:12-19`; `app/sync/StationUpload.java:27-29`; `sqlite/V1__security.sql:48-59`

### Inferences
- Las estadísticas por empleado (ajustes, anulaciones de sus compras, faltantes de sus turnos) se pueden calcular uniendo `purchases.created_by`, las líneas, `shifts.opened_by/closed_by` y `voided_by`. No requieren tablas nuevas, salvo si se quiere el tiempo de atención.
- Como la auditoría de la caja se queda local, un resumen en la nube de "quién hizo qué" en las cajas debería salir de los hechos sincronizados y no del `audit_log`.

### Gaps
- No se pudo confirmar si hay planes de un rol de cajero sin permiso de ajuste. Los documentos solo hablan de dos roles.

## 4. Estación sin conexión: qué datos hay en el mostrador

### Takeaway
La caja (SQLite) tiene las leyes, las tarifas vigentes, la configuración, la organización, sus propias compras y las de las otras cajas de su sede. **No recibe las cotizaciones de referencia.** Por eso el margen frente al mercado y la ganancia estimada no se pueden calcular sin conexión con datos frescos.

### Cited Findings
- La caja descarga `StationRates`, que trae leyes, tarifas y configuración (redondeo, edad máxima, ajuste permitido). **No trae cotizaciones.** — `app/sync/StationRates.java`
- Ciclo: baja la organización (sede, usuarios con hash Argon2), sube la cola de salida, baja las tarifas y luego los cambios de su sede después de su cursor, en páginas de 500 y hasta 20 páginas por ciclo. — `backend/local/src/main/java/co/posgomez/local/sync/Synchronizer.java:17-21,55`; `app/sync/ChangeFeed.java`
- Entidades sincronizadas: `SHIFT, SELLER, PURCHASE, CASH_MOVEMENT, LEDGER_MOVEMENT, SMELTING_LOT`. Los vendedores son de toda la empresa; el resto es por sede. — `app/ChangeLog.java:12-19`; `app/sync/ChangeFeed.java:19-22`
- La tabla `reference_quotes` existe en SQLite, pero la sincronización no la llena. El comentario de `MarketPrices` dice que las cajas la reciben "on sync", lo que **contradice** `StationRates`. — `sqlite/V2__gold_rates.sql:14-23`; `app/gold/MarketPrices.java` (javadoc); `app/sync/StationRates.java`
- `DashboardService` y `AnalyticsService` están en el módulo `api`, compartido por la nube y la caja. En la caja muestran los datos locales. — `backend/api/src/main/java/co/posgomez/api/dashboard/DashboardController.java:92,100`; `docs/plan/plan-backend-f1.md` (hito 9: "En la caja muestra los datos locales")

### Inferences
- Para un asesor en el mostrador sin conexión habría que sincronizar al menos la última cotización, o las de los últimos días, junto con `StationRates`. Sin eso, la ganancia estimada en vivo solo podría usar la tarifa y el margen configurado como sustitutos del mercado.
- El historial de vendedores (frecuencia, RFM) está disponible en la caja, con un límite: solo trae las compras de su sede, aunque los vendedores sean de toda la empresa.

### Gaps
- No se verificó si `AnalyticsService` en la caja devuelve el margen como nulo (por falta de cotizaciones) o si toma cotizaciones registradas a mano en la caja. El permiso `SET_RATES` es solo del dueño.

## 5. Datos que no se capturan y bloquean funciones del asesor

### Takeaway
Las brechas principales son siete: no se registra la prueba del oro por línea, no hay fotos, no se guarda la cotización usada en cada compra, no hay margen objetivo distinto del margen de tarifa, no hay condiciones de la fundidora, no hay periodo de retención y los descuentos de la fundidora van en un solo monto. Las estadísticas por empleado y la frecuencia de vendedores sí se pueden derivar.

### Cited Findings
- **Fotos:** la especificación las pide por línea, pero quedaron "pendientes para más adelante (Supabase Storage)". No existen en el dominio. — `docs/especificacion/funcionalidades-backend.md` §4; `docs/plan/plan-backend-f1.md:103,115`; `domain/purchase/PurchaseLine.java`
- **Método y resultado de la prueba de pureza por línea:** no existen campos. La pureza se copia de la ley. — `domain/purchase/PurchaseLine.java:33`; `app/purchase/PurchaseService.java` (`PurchaseLine.create(..., karat.purity(), ...)`)
- **Margen objetivo:** solo existe `buyMargin`, que es el margen para el autocálculo de tarifas. `maxAdjustment` es el tope de ajuste. No hay un margen mínimo aceptable por compra ni umbrales de alerta configurables; los del tablero están fijos en el frontend. — `domain/gold/Settings.java:26`; `frontend/src/pages/DashboardPage.tsx:78-101`
- **Condiciones de la fundidora:** la venta guarda finos liquidados, precio por gramo fino y un solo monto de `deductions`. No hay configuración de tarifa de refinación por gramo, porcentaje de pago ni fletes desglosados. — `domain/smelting/SmeltingLot.java:72-87`; etiqueta "Descuentos (refinación, fletes)" en `frontend/src/pages/SmeltingPage.tsx:325`
- **Merma:** solo hay una tolerancia global (`smeltingLossTolerance` = 1,5 %), sin expectativas por tipo de oro o por ley. El lote mezcla leyes y tipos, aunque las entradas guardan la ley de cada una y el tipo se puede sacar de la línea. — `domain/gold/Settings.java:71`; `domain/smelting/SmeltingLot.java:52`
- **Periodo de retención antes de fundir:** no existe. Una compra solo no se puede anular cuando ya está en un lote. — `app/purchase/PurchaseService.java:295-300`; `app/smelting/SmeltingService.java` (método `create`)
- **Cotización en cada compra:** no hay `quote_id` ni precio de mercado congelado en `purchases`. El tablero lo reconstruye a posteriori con `QuoteBook`. — `pg/V3__purchases.sql`; `app/dashboard/AnalyticsService.java:366-382`
- **Dirección del ajuste:** `adjustmentPercent()` es un valor absoluto. Para saber si el empleado pagó más o menos que la tarifa hay que comparar `price_cents` con `rate_price_cents`. — `domain/purchase/PurchaseLine.java:118`
- **Pronóstico de efectivo:** hay historial completo (`cash_movements`, turnos con base, esperado y contado), pero las consignaciones y retiros del banco son `CASH_IN`/`CASH_OUT` con nota libre, sin categoría. No hay traslados entre cajas ni caja de bancos; la fase 3 trae transferencias y Nequi. — `domain/cash/CashMovement.java`; `docs/especificacion/funcionalidades-backend.md` §6
- **Venta del lote fuera del flujo de caja:** lo recibido de la fundidora no entra a ningún turno ni cuenta, así que el ciclo de capital se calcula, pero no se refleja en caja. — `docs/plan/plan-backend-f1.md` (decisiones del hito 7)
- **Báscula:** el peso se escribe a mano. La lectura de la balanza por puerto serie está "aparte", así que no hay forma de saber si un peso fue tecleado o leído. — `docs/especificacion/funcionalidades-backend.md` ("Fuera de F1")
- **Hora de inicio de la compra:** solo existe `createdAt` (confirmación). No hay duración de la atención. — `domain/purchase/Purchase.java:23`
- **Datos del vendedor para segmentar:** solo documento, nombre y celular. No hay origen, municipio, tipo (minero o particular) ni notas. El `goldType` de la línea (`MINE`) es el único indicio. — `domain/purchase/Seller.java`; `domain/purchase/PurchaseLine.java` (`GoldType`)

### Inferences
- Lo que se puede construir **sin nuevos datos**:
  - ganancia estimada en vivo (en la nube);
  - precio máximo para un margen objetivo;
  - tarifa sugerida desde el mercado;
  - antigüedad de bóveda;
  - frecuencia, recencia y monto de vendedores (RFM);
  - valores atípicos de peso o precio frente al historial del vendedor y de la ley;
  - estadísticas de ajustes y anulaciones por empleado;
  - merma histórica media por lote;
  - deducción histórica de la fundidora como porcentaje del bruto;
  - resumen diario en lenguaje natural a partir de `Analytics`.
- Lo que necesita **nuevos datos o configuración**:
  - expectativas de merma por tipo de oro o por ley (habría que atribuir la merma del lote a sus entradas);
  - condiciones de la fundidora desglosadas;
  - alertas de pureza o prueba;
  - margen objetivo y umbrales configurables;
  - pronóstico de efectivo con categorías de movimientos;
  - ganancia estimada sin conexión, que requiere sincronizar las cotizaciones.

### Gaps
- No se encontró ninguna mención de un "asesor" ni de un periodo de retención en `docs/decisiones/` ni en el glosario. No se leyeron todos los ADR uno por uno; solo la especificación, el plan y las ideas de Jewellosoft.

## 6. Reglas de negocio ya decididas (docs/)

### Takeaway
Hay cuatro reglas firmes que el asesor debe respetar: las tarifas nunca se aplican solas (el dueño las aplica), solo se paga en efectivo en la fase 1, la retroventa, la UIAF/SAGRILAFT y el KYC/RUCOM están fuera del alcance, y todo cálculo va en el dominio para que la nube y la caja den el mismo resultado.

### Cited Findings
- "Las tarifas no cambian solas: el dueño las aplica". La consulta automática de F3 también exige que el dueño confirme. — `docs/especificacion/funcionalidades-backend.md` §2; `app/gold/MarketPrices.java` (javadoc); `frontend/src/pages/RatesPage.tsx:2`
- Solo efectivo en la fase 1 (decisión del 2026-12-02). Transferencias y Nequi llegan en la fase 3. — `domain/purchase/Purchase.java` (javadoc); `docs/plan/plan-backend-f1.md:105`
- Fuera del alcance (2026-12-02): retroventa, KYC/PEP/RUCOM y alertas o reportes UIAF/SAGRILAFT. — `docs/especificacion/funcionalidades-backend.md` §3, §5, §8; `docs/plan/plan-backend-f1.md:3`
- Los cálculos viven en el dominio para que la nube y la caja den el mismo resultado, sin errores de coma flotante. — `domain/gold/RateCalculator.java` (javadoc)
- Siempre se guarda el precio exacto; el redondeo es opcional (decisión del 2026-12-01). — `domain/gold/Rounding.java`; `docs/especificacion/funcionalidades-backend.md` §2
- Un margen de 0 % es válido. — `docs/especificacion/funcionalidades-backend.md` §2; `domain/gold/Settings.java` (`percentage(buyMargin, ..., false)`)
- Regla de sala limpia (ADR-006): solo se toman ideas de terceros, nunca código. — `docs/referencia/jewellosoft/ideas.md`

### Inferences
- Un asesor basado en reglas debe **sugerir y explicar**, no actuar. Esto aplica sobre todo a las tarifas, que van por el flujo `preview` → dueño aplica.
- Si una alerta toca el cumplimiento (por ejemplo, "vendedor con montos inusuales"), debe presentarse como dato operativo y no como reporte UIAF, para respetar la exclusión de alcance.

### Gaps
- La matriz de permisos dice "propuesta, por confirmar" en el plan, aunque ya está implementada así. — `docs/plan/plan-backend-f1.md:55`
