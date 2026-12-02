# Funcionalidades del backend: compraventa de oro

Especificación funcional en modo sala limpia (ver ADR-006). Describe **qué** hace el sistema, nunca **cómo** lo hacen otros productos.
Las ideas de referencia salen de Jeloda (ver `docs/referencia/jeloda/`) y de sistemas de empeño. Todo lo demás es diseño propio.
Fecha de esta versión: 2026-12-01. Reemplaza la versión anterior, que estaba escrita para una joyería.

**Fases:**
- **F1:** lo mínimo para operar la compraventa piloto.
- **F2:** lista para venderla a otras compraventas.
- **F3:** diferenciadores.

⚖️ = hay que confirmarlo con abogado o contador antes de usarlo en producción.

## El negocio

- **Qué compra:** solo **oro**, en distintas leyes.
- **A quién le compra:**
  - **particulares:** joyas, monedas, oro suelto,
  - **mineros y barequeros**.
- **Retroventa:** hace **compraventa con pacto de retroventa** (préstamo con oro).
- **Qué hace con el oro:** lo **funde en el local** y **vende los lotes a una fundidora o C.I.**
- **Qué no hace:** no vende joyas al público.

## Idea central: el kardex de gramos

Toda operación que mueve oro registra un **movimiento**. Cada movimiento guarda:
- sede,
- ley,
- gramos brutos,
- **gramos finos** (brutos × pureza),
- origen,
- documento,
- fecha.

| Operación | Efecto |
|---|---|
| Compra | entrada |
| Retroventa | entrada en custodia |
| Rescate | salida de custodia |
| Vencimiento de una retroventa | de custodia a propio |
| Fundición | salida del oro que entra al crisol y entrada de la granalla |
| Venta a la fundidora | salida |
| Ajuste | entrada o salida, con permiso |

De ahí salen la bóveda, el cuadre diario, la merma y la ganancia por lote.

---

## 1. Organización, usuarios y seguridad (F1)

- **Estructura:** empresa → sedes. Cada sede tiene su bóveda y sus cajas.
- **Roles:**
  - **Dueño:** el único que ve y opera en todas las sedes.
  - **Administrador:** una sola sede.
  - La matriz de permisos está en `docs/plan/plan-backend-f1.md`.
- **Alcance por sede:** el backend filtra todo por la sede del usuario. Si alguien pide un recurso de otra sede, recibe 404.
- **Sesión:**
  - JWT corto más un token de renovación por dispositivo.
  - Contraseñas con Argon2 y límite de intentos.
  - El primer inicio de sesión de un dispositivo siempre necesita conexión.
- **Dispositivos (cajas):**
  - registro con su sede,
  - última conexión y última sincronización,
  - revocación,
  - rango de consecutivos para comprobantes.
- **Auditoría:** quién cambió qué y cuándo, en tarifas, compras, contratos, caja, configuración y usuarios.

## 2. Tarifas del oro (F1; consulta automática en F3)

- **Leyes:** 24K, 22K, 21K, 18K, 14K, 10K y 9K, cada una con **pureza en milésimas configurable**. Hay una sola pureza por ley: la que se guarda es la que se muestra.
- **Tarifa de compra por ley:**
  - precio por gramo, vigencia, fuente y responsable,
  - cada cambio es un registro nuevo, así queda el historial.
- **Precio de referencia del gramo fino:**
  - `USD por onza troy × TRM ÷ 31,1035`.
  - En F1 se escriben a mano el precio internacional y la TRM, o el valor del 24K.
  - En F3 la consulta es automática y programada, y el dueño confirma antes de aplicar.
- **Autocálculo en el dominio:**
  - precio de cada ley = referencia × pureza × (1 − margen de compra),
  - siempre se muestra y guarda el **precio exacto**; el redondeo es opcional: sin redondeo, hacia abajo o hacia arriba, a un múltiplo configurable ($50, $100, $1.000…), por separado para la tarifa y para el total; cada compra guarda exacto, redondeado y diferencia,
  - un margen de 0% es válido.
- **Tarifa vieja:** se fija una antigüedad máxima. Pasado ese tiempo, la caja avisa y pide autorización para comprar.
- **Permiso:** solo el dueño fija tarifas.

## 3. Vendedores y debida diligencia (F1, al final del plan)

- **Vendedor básico** (desde la compra): tipo y número de documento, nombres, celular y autorización de datos (Ley 1581).
- **Vendedor completo:**
  - dígito de verificación,
  - persona natural o jurídica,
  - municipio DIAN,
  - responsabilidades fiscales.
- **Mineros y barequeros:**
  - RUCOM o inscripción como barequero,
  - municipio de extracción y vigencia,
  - soportes ⚖️.
- **KYC:**
  - PEP,
  - origen del oro y de los fondos,
  - nivel de riesgo,
  - vigencia anual ⚖️.
- **Huella o foto del vendedor:** se guarda como adjunto.

## 4. Compra de oro (F1)

- **Contrato de compra:** vendedor, sede, caja y turno, más una o varias **líneas**. Cada línea tiene:
  - descripción (anillo, cadena, oro de mina…),
  - ley declarada,
  - peso bruto,
  - descuento por piedras o impurezas,
  - peso neto,
  - gramos finos,
  - precio por gramo y valor,
  - fotos.
- **Precio:**
  - sale de la tarifa vigente de la ley,
  - se puede ajustar dentro de un rango; fuera del rango necesita autorización del dueño.
- **Pago:**
  - sale de la caja del turno, **solo en efectivo** en la fase 1 (transferencias y Nequi en la fase 3),
  - comprobante numerado (80 mm y A4).
- **Kardex:** la compra genera la entrada de gramos.
- **Estado del oro:** en bóveda → en fundición → en lote → vendido.
- **Sin conexión:** funciona en la caja, con UUID v7 e idempotencia.
- **Anulación:** solo el dueño, con motivo. Revierte la caja y el kardex.
- **Por decidir:**
  - documento soporte DIAN para compras a no obligados a facturar ⚖️,
  - retención en la fuente ⚖️,
  - evaluación de cumplimiento antes de pagar.

## 5. Retroventa (F1)

- **Contrato:** vendedor, líneas con el mismo pesaje de la compra, valor entregado, **plazo**, **tasa** ⚖️ y vencimiento (hora de Colombia).
- **Custodia:** el oro no se puede fundir ni vender mientras el contrato está vigente.
- **Operaciones:**
  - **pago de intereses**,
  - **prórroga**,
  - **rescate**: el cliente paga el capital más los intereses y se registra la salida de custodia.
- **Vencimiento:** pasado el plazo y la gracia configurable ⚖️, el oro **pasa a propio**.
- **Consultas:** contratos por vencer y vencidos, saldo de cada contrato y cartera total.

## 6. Caja y turnos (F1)

- **Cajas por sede:** en la fase 1 solo efectivo; bancos y Nequi en la fase 3.
- **Turno:** apertura con base, egresos (compras y retroventas), ingresos (intereses y rescates), otros movimientos y cierre con **arqueo** y diferencia.
- **Traslados entre cajas.**

## 7. Fundición y venta a la fundidora o C.I. (F1)

- **Lote de crisol:**
  - se arma con las compras propias o las retroventas vencidas que entran,
  - registra los gramos de entrada y la granalla o barra obtenida,
  - calcula la merma % y avisa si supera la tolerancia configurada.
- **Ley:** la estimada y, después, la **ley del ensayo**.
- **Venta del lote:**
  - comprador (fundidora o C.I.), gramos, ley liquidada, precio por gramo fino, descuentos y valor recibido,
  - soportes.
- **Ganancia por lote:** lo que se pagó por el oro que entró frente a lo que pagó la fundidora.

## 8. Cumplimiento UIAF / SAGRILAFT (F1 base, F2 completo)

- **Señales automáticas:**
  - efectivo sobre umbral ⚖️ y frecuencia inusual,
  - KYC vencido, PEP y minero sin RUCOM, que llegan con §3.
- **Gestión de alertas:** pendiente → operación inusual → escalada a ROS, o descartada con justificación. Decide el dueño, que actúa como oficial de cumplimiento ⚖️.
- **Reportes** en el formato que exija la UIAF ⚖️: ROS, ausencia de ROS, efectivo y anexos.

## 9. Dashboard (F1)

- Oro comprado hoy: gramos, gramos finos y valor.
- Bóveda por ley y cartera en retroventa.
- Contratos que vencen pronto y último lote fundido con su merma.
- El dueño ve el consolidado y cada sede. El administrador solo ve la suya.

## 10. Sincronización sin conexión (F1)

- **Ya hecho:** cola de salida con idempotencia.
- **Pendiente:**
  - bajar solo los cambios (cursor) y solo los datos de la sede,
  - subir compras, retroventas, intereses, rescates, turnos, vendedores y kardex,
  - manejar conflictos.

## Fuera de F1

- **F2:**
  - documento soporte y factura DIAN ⚖️ (si no entran en F1),
  - reportes UIAF completos,
  - consolidado diario con cierre,
  - consulta de RUCOM en línea.
- **F3:**
  - precio internacional y TRM automáticos,
  - cobro de retroventas por WhatsApp,
  - OCR de cédula,
  - SaaS para varias empresas.
- **Aparte:**
  - instalador de la caja (Tauri + GraalVM),
  - lectura de balanza por puerto serie desde la caja; el backend solo recibe el peso.
