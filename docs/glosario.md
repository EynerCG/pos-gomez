# Glosario español → inglés

El código, la base de datos y la API usan estos nombres (ADR-010). Agrega aquí cada término nuevo antes de usarlo en el código.

## Organización y seguridad

| Español (negocio) | Inglés (código) | Tabla / ruta |
|---|---|---|
| Sede | `Branch` | `branches`, `/api/branches` |
| Usuario | `User` (`username`) | `users`, `/api/users` |
| Dueño | `Role.OWNER` | — |
| Administrador | `Role.ADMIN` | — |
| Permiso / matriz de permisos | `Permission` / `PermissionMatrix` | — |
| Alcance (qué sedes ve el usuario) | `Scope` | — |
| Caja (PC de la sede) | `Station` | `stations`, `/api/stations` |
| Prefijo de comprobantes de la caja | `prefix` | — |
| Sesión, token de renovación | `Session`, `refreshToken` | `sessions`, `/api/auth/refresh` |
| Ingresar / salir | `login` / `logout` | `/api/auth/login`, `/api/auth/logout` |
| Auditoría | `AuditEntry`, `AuditLog` | `audit_log`, `/api/audit` |
| Instalación inicial (primer dueño) | `InitialSetup`, `setUpOwner` | `POS_OWNER_USERNAME` |

## Oro y precios

| Español (negocio) | Inglés (código) | Tabla / ruta |
|---|---|---|
| Ley (24K, 18K…) | `Karat` (`code`) | `karats`, `/api/gold/karats` |
| Pureza en milésimas | `Purity` (`thousandths`) | `purity_thousandths` |
| Gramos / gramo fino | `Grams` / `fineGramPrice` | — |
| Dinero, en centavos | `Money` (`amount`, `cents`) | columnas `*_cents` |
| Cotización de referencia (USD/oz, TRM) | `ReferenceQuote` (`usdPerOunce`, `trm`) | `reference_quotes`, `/api/gold/quotes` |
| Tarifa de compra por ley | `BuyRate` (`pricePerGram`) | `buy_rates`, `/api/gold/rates` |
| Autocálculo / vista previa | `autoCalculate` / `preview` | `/api/gold/rates/auto-calculate`, `/preview` |
| Precio exacto / redondeado | `Price` (`exact`, `rounded`, `difference`) | — |
| Redondeo (ninguno, hacia abajo, hacia arriba) | `Rounding` (`NONE`, `DOWN`, `UP`, `multiple`) | — |
| Margen de compra | `buyMargin` | — |
| Tarifa vencida (antigüedad máxima) | `expired` (`maxRateAge`) | — |
| Ajuste máximo sin autorización | `maxAdjustment` | — |
| Merma tolerada de fundición | `smeltingLossTolerance` | — |
| Configuración de la empresa | `Settings` (`CompanyInfo`: `name`, `taxId`…) | `settings`, `/api/settings` |
| Simulador de compra | `simulate` / `Quote` | `/api/gold/simulate` |

## Compra, caja y kardex (hitos 4 y 6)

| Español (negocio) | Inglés (código) | Tabla / ruta |
|---|---|---|
| Vendedor (quien le vende oro al negocio) | `Seller` | `sellers`, `/api/sellers` |
| Autorización de datos (Ley 1581) | `dataConsent` | — |
| Compra de oro / línea de compra | `Purchase` / `PurchaseLine` | `purchases`, `purchase_lines`, `/api/purchases` |
| Tipo de oro: suelto (incluye chatarra y joyas) / fundido | `GoldType` (`LOOSE`, `SMELTED`) | `gold_type` |
| Número de piezas (opcional, la pantalla de compra ya no lo pide) | `pieces` | — |
| Peso bruto / descuento / peso neto / gramos finos | `grossGrams` / `deductionGrams` / `netGrams` / `fineGrams` | — |
| Precio de la tarifa / precio acordado | `ratePricePerGram` / `pricePerGram` | — |
| Clave de idempotencia | `idempotencyKey` | — |
| Comprobante | `Receipt` (`number`) | `/api/purchases/{id}/receipt` |
| Anular | `void` | `/api/purchases/{id}/void` |
| Turno / base / arqueo | `Shift` / `openingCash` / `countedCash`, `expectedCash`, `difference` | `shifts`, `/api/shifts` |
| Movimiento de efectivo (pago, devolución, entrada, salida) | `CashMovement` (`PURCHASE_PAYMENT`, `PURCHASE_VOID_RETURN`, `CASH_IN`, `CASH_OUT`) | `cash_movements` |
| Kardex de gramos / movimiento | `LedgerMovement` | `ledger_movements` |
| Bóveda (saldo por ley) | `vault` / `Balance` | `/api/vault` |
| Numeración de comprobantes | `ReceiptNumbers`, `NumberingService` | `receipt_sequences`, `/api/receipt-numbers` |
| Formato del comprobante (80 mm o A4) / decimales del peso | `receiptFormat` / `weightDecimals` | `/api/settings` |
| Cola de salida | `Outbox` / `ChangeLog` | `outbox` (solo en la caja) |
| Dónde se opera (sede, caja, prefijo) | `OperatingPoint` | — |

## Fundición (hito 7)

| Español (negocio) | Inglés (código) | Tabla / ruta |
|---|---|---|
| Lote de crisol | `SmeltingLot` (`IN_CRUCIBLE`, `SMELTED`, `ASSAYED`, `SOLD`, `CANCELLED`) | `smelting_lots`, `/api/smelting/lots` |
| Pieza que entra al crisol | `SmeltingLot.Input` | `smelting_lot_inputs` |
| Granalla / merma | `grainGrams` / `lossGrams`, `lossPercent` | `/api/smelting/lots/{id}/smelt` |
| Ley ensayada | `assayedPurity` | `/api/smelting/lots/{id}/assay` |
| Fundidora o C.I. / liquidación | `buyer` / `Sale` (`amountReceived`, `deductions`) | `/api/smelting/lots/{id}/sell` |
| Ganancia del lote | `profit` | — |

## Para los próximos hitos

| Español (negocio) | Inglés (código) |
|---|---|

## Reportes

| Español (negocio) | Inglés (código) | Tabla / ruta |
|---|---|---|
| Reporte por rango de fechas | `ReportService.Report` | `/api/reports/summary` |
| Exportar a Excel | `ExcelReport` | `/api/reports/export.xlsx` |
| Resumen por ley | `KaratTotal` | hoja «Resumen por ley» |

## Unidades de peso

| Español (negocio) | Inglés (código) | Equivalencia por defecto |
|---|---|---|
| Unidad de peso | `WeightUnit` | — |
| Gramo | `WeightUnit.GRAM` | 1 g |
| Castellano | `WeightUnit.CASTELLANO` | 4,6 g (8 tomines) |
| Tomín | `WeightUnit.TOMIN` | 0,575 g |
| Real | `WeightUnit.REAL` | 0,287 g |
| Grano | `WeightUnit.GRAIN` | 1/12 tomín: 0,048 g |
| Onza troy | `WeightUnit.TROY_OUNCE` | 31,1034768 g (fija) |
| Equivalencias de peso | `WeightEquivalences` (`settings.weights`) | Banco de la República |
| Desglose en castellanos y tomines | `WeightEquivalences.Breakdown` | — |

| Término del negocio | En el código | En la base y la API |
|---|---|---|
| Consulta automática del mercado | `MarketPrices` (`GoldSource`, `TrmSource`) | `/api/gold/market` |
| Lectura de una fuente | `MarketPrices.Reading` | `gold[]`, `trm` |
| Unir vendedores duplicados | `PurchaseService.mergeSellers`, `Seller.mergedInto` | `sellers.merged_into`, `/api/sellers/{id}/merge` |
| Serie del comprobante (continua o anual) | `ReceiptSeries` | `settings.yearly_numbering` |
| Página de resultados | `Page` (`number`, `size`) | `page`, `limit` |
| Bloqueo por intentos fallidos | `LoginThrottle` | 429, `Retry-After` |
| Credenciales de la caja | `StationCredentials`, `CredentialStore` | `station-credentials.dat`, `/api/station/credentials` |
| Identificador de la solicitud | `RequestIdFilter` (MDC `requestId`) | `X-Request-Id` |
| Monitoreo | `ErrorLog`, `MonitoringController` | `/api/monitoring` |
