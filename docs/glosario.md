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

## Para los próximos hitos

| Español (negocio) | Inglés (código) |
|---|---|
| Compra de oro / línea de compra | `Purchase` / `PurchaseLine` |
| Vendedor (quien le vende oro al negocio) | `Seller` |
| Comprobante | `Receipt` |
| Kardex de gramos / movimiento | `GoldLedger` / `LedgerMovement` |
| Bóveda | `Vault` |
| Caja (dinero) / turno / arqueo | `CashDrawer` / `Shift` / `CashCount` |
| Retroventa (pacto de retroventa) | `Repurchase` (`RepurchaseAgreement`) |
| Interés / prórroga / rescate | `Interest` / `Extension` / `Redemption` |
| Custodia | `Custody` |
| Fundición / lote de crisol / granalla / merma | `Smelting` / `SmeltingLot` / `Grain` / `Loss` |
| Ley ensayada | `AssayedPurity` |
| Fundidora o C.I. | `Refinery` |
| Debida diligencia (KYC) / PEP / RUCOM | `DueDiligence` (KYC) / `Pep` / `Rucom` |
| Alerta UIAF / ROS | `ComplianceAlert` / `SuspiciousActivityReport` (ROS) |
| Cola de salida | `Outbox` |
