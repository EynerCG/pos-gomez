# Jewellosoft: ideas para inspirarse

**Fecha:** 2026-12-02
**Repositorio:** github.com/SudeeptoBhakat/Jewellosoft (Python/Django en el backend y app de escritorio; actualizado en noviembre de 2026).
**Regla:** sala limpia (ADR-006). Su licencia ("JewelloSoft Community License v1.0") permite **estudiar** el código, pero **prohíbe usarlo en un producto comercial**. Aquí solo hay ideas descritas con nuestras palabras. **No se copia código** a `pos-gomez`. Las copias que se bajaron para leer se borraron al terminar.

## Qué se revisó

| Área | Qué hace Jewellosoft |
|---|---|
| Compra de metal viejo | Comprobante de compra con cliente, tipo de metal (oro o plata), descripción, **número de piezas**, pureza en texto ("22K"), peso bruto, peso neto, tarifa del momento y valor. El valor queda guardado para que no cambie si cambia la tarifa. Tiene un estado: sin aplicar, o aplicado a una factura o cotización. |
| Tarifas | Historial de tarifas por metal con precio y hechura por cada 10 g (convención de la India), más una fuente. |
| Numeración | Un contador por tipo de documento y por tienda, que reinicia cada año (por ejemplo `PV-2026-0001`). Permite **fijar el siguiente número** y tiene un **comando de reparación** que recalcula los contadores desde el número más alto guardado. |
| Pagos | Abonos con medio de pago y número de referencia, y anulación con quién, cuándo y motivo. Libro de caja de entradas y salidas, y cuenta por cliente con débitos y créditos. |
| Motor de cálculo | Una sola fuente del cálculo (backend), igual al del frontend. Calcula el oro viejo contra una pieza nueva en tres casos, con redondeo final al peso y el ajuste guardado aparte. |
| Sincronización | El hilo en segundo plano solo renueva la licencia; no sincroniza datos de negocio. |
| Configuración de la tienda | Formato de fecha, precisión decimal, plantilla del PDF y datos fiscales. |

## Lo que ya tenemos igual o mejor

- **Precio y valor congelados al comprar:** cada línea guarda la tarifa y el precio acordado (`PurchaseLine`).
- **Anulación con motivo, quién y cuándo** (`Purchase.voided`).
- **Libro de caja:** nuestros movimientos de turno, con arqueo, que ellos no tienen.
- **Una sola fuente del cálculo:** el backend y el simulador `/api/gold/simulate`.
- **Ajuste por redondeo guardado:** lo exacto, lo redondeado y la diferencia.
- **Pureza:** ellos la guardan como texto libre; nosotros usamos una tabla de leyes con pureza en milésimas.
- **Sincronización:** la nuestra sube, baja y resuelve conflictos; la de ellos solo renueva la licencia.

## Ideas que valen la pena

**Implementadas el 2026-12-02:** la 1 (piezas, opcional y solo para joyas, junto con el tipo de oro: suelto por defecto, joya o de mina), la 2, la 3 y la 5. Siguen pendientes la 4 y la 6.

| # | Idea | Para qué nos sirve | Esfuerzo |
|---|---|---|---|
| 1 | **Número de piezas por línea de compra** | "3 anillos de 18K, 12,4 g" en una sola línea, sin pesarlos aparte. Sale en el comprobante y en el lote de fundición. | Bajo |
| 2 | **Fijar el siguiente número de comprobante** (solo el dueño) | Si la compraventa viene de talonarios de papel, el sistema arranca, por ejemplo, en `C1-004521` y no pisa los números ya entregados. | Bajo |
| 3 | **Reparar la numeración** desde el número más alto guardado | Seguro por si se restaura una copia de seguridad vieja de la caja: evita números repetidos. | Bajo |
| 4 | **Numeración que reinicia cada año** (opcional por configuración) | Comprobantes del tipo `C1-2027-000001`, más fáciles de archivar por año. | Medio: cambia el formato del número. |
| 5 | **Plantilla y precisión del comprobante en la configuración** | Elegir 80 mm o A4 por defecto y cuántos decimales de peso imprimir (2 o 3). | Bajo |
| 6 | **Número de referencia en los movimientos de caja** | Hoy no hace falta (todo es en efectivo), pero queda listo para transferencias y Nequi en la fase 3. | Bajo, para después |

## Ideas que no aplican

- **Oro viejo como parte de pago de una joya nueva** (sus tres casos de liquidación): no vendemos joyas.
- **Cuenta corriente del cliente y anticipos:** no hay ventas a crédito ni apartados.
- **IVA (GST) de la India y tarifa por cada 10 g:** no aplican en Colombia.

## Frontend (revisado 2026-12-03, solo ideas; la copia se borró)

Su frontend es React 19 + Vite, JavaScript y CSS propio, con tema oscuro negro y dorado (genérico "lujo"). **No tomamos su aspecto**: pos-gomez tendrá identidad visual propia. Ideas de organización que sí valen:

| Idea | Cómo la usamos |
|---|---|
| **Pestañas tipo navegador** dentro de la app: varias facturas abiertas a la vez, cada una con su estado y un botón "+" | Varias compras abiertas a la vez (un vendedor espera mientras se pesa lo de otro). |
| **Barra lateral por secciones** (Principal, Registros, Gestión, Sistema) | Operación, Registros, Oro y precios, Administración. |
| **Barra superior con las tarifas del día** y accesos rápidos | Cinta con USD/oz, TRM y gramo fino, con aviso si la tarifa venció. |
| **Tablero** con indicadores, últimos documentos y acciones rápidas | Igual, con bóveda por ley y efectivo en caja. |
| **Un manejador de errores por pestaña**, avisos tipo toast, indicador de conexión | Igual, más el estado de sincronización de la caja. |
| **Tema guardado** en el navegador para que no parpadee al abrir | Claro y oscuro. |
