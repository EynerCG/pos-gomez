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
| Peso bruto / descuento / peso neto / gramos finos | `grossGrams` / `deductionGrams` / `netGrams` / `fineGrams` | — |
| Precio de la tarifa / precio acordado | `ratePricePerGram` / `pricePerGram` | — |
| Clave de idempotencia | `idempotencyKey` | — |
| Comprobante | `Receipt` (`number`) | `/api/purchases/{id}/receipt` |
| Anular | `void` | `/api/purchases/{id}/void` |
| Turno / base / arqueo | `Shift` / `openingCash` / `countedCash`, `expectedCash`, `difference` | `shifts`, `/api/shifts` |
| Movimiento de efectivo (pago, devolución, entrada, salida) | `CashMovement` (`PURCHASE_PAYMENT`, `PURCHASE_VOID_RETURN`, `CASH_IN`, `CASH_OUT`) | `cash_movements` |
| Kardex de gramos / movimiento | `LedgerMovement` | `ledger_movements` |
| Bóveda (saldo por ley) | `vault` / `Balance` | `/api/vault` |
| Numeración de comprobantes | `ReceiptNumbers` | `receipt_sequences` |
| Cola de salida | `Outbox` / `ChangeLog` | `outbox` (solo en la caja) |
| Dónde se opera (sede, caja, prefijo) | `OperatingPoint` | — |

## Para los próximos hitos

| Español (negocio) | Inglés (código) |
|---|---|
| Fundición / lote de crisol / granalla / merma | `Smelting` / `SmeltingLot` / `Grain` / `Loss` |
| Ley ensayada | `AssayedPurity` |
| Fundidora o C.I. | `Refinery` |
| Debida diligencia (KYC) / PEP / RUCOM | `DueDiligence` (KYC) / `Pep` / `Rucom` |
| Alerta UIAF / ROS | `ComplianceAlert` / `SuspiciousActivityReport` (ROS) |
