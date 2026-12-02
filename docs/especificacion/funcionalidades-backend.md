# Funcionalidades del backend

Especificación funcional (sala limpia, ver ADR-006). Combina lo que hacen el **módulo de joyería de Jeloda** (J) y **Aurum POS** (A), más lo **propio** (P) que exige trabajar sin conexión en Colombia. Se describe *qué* hace el sistema, no *cómo* lo hacen ellos. Inventario hecho el 2026-12-01.

Fases: **F1** = mínimo para vender en la joyería piloto · **F2** = listo para vender a otras joyerías · **F3** = diferenciadores.

## Idea central: el kardex de gramos (P)

Toda operación que mueve metal registra un **movimiento de gramos**: material, ley, gramos brutos, gramos finos, sede, origen y documento. Ejemplos: compra a un proveedor, retoma, venta, envío al orfebre o devolución, fundición, ajuste. Con ese registro único salen la bóveda, el consolidado diario, el saldo por metal y el control de merma, sin cálculos repartidos. Se diseña en F1 aunque sus reportes lleguen en F2.

---

## 1. Organización, usuarios y seguridad — F1 (A + P)
- Empresa → sedes. Usuarios con un rol por sede: **Dueño > Administrador > Gerente > Cajero**, y **Orfebre** para el taller.
- Matriz de permisos por rol: quién vende, quién cambia tarifas o inventario, quién ve reportes y quién gestiona personal.
- Invitaciones de personal. Activar o desactivar usuarios.
- **Dispositivos registrados:** nombre, sede, última conexión y última sincronización; revocar un dispositivo; rango de consecutivos por dispositivo.
- Sesión: JWT corto más un token de renovación por dispositivo. Contraseñas con Argon2. Límite de intentos. Primer inicio de sesión de un dispositivo siempre con conexión.
- **Auditoría:** quién cambió qué y cuándo en inventario, tarifas, ventas, configuración y personal.

## 2. Terceros (clientes y proveedores) — F1 básico / F2 completo (J)
- Datos para la DIAN:
  - tipo de identificación (CC, NIT, CE, pasaporte, PEP…) con dígito de verificación,
  - persona natural o jurídica,
  - nombres o razón social,
  - correo, celular o WhatsApp, dirección,
  - municipio según el código DIAN.
- Responsabilidades fiscales: responsable de IVA, gran contribuyente, autorretenedor, régimen simple y actividad económica (CIIU).
- F2: consultar datos del tercero en el proveedor DIAN.
- Autorización de tratamiento de datos (Ley 1581).

## 3. Materiales y cotizaciones del metal — F1 (J + A)
- **Catálogo de materiales** con código, nombre, kilataje y pureza en milésimas:
  - **Oro:** 24K, 22K, 18K, 14K, 10K y 9K.
  - **Plata:** 999, 925 y 800.
  - **Otros:** platino, paladio, acero, aluminio, bronce, cobre, hierro, latón y titanio.
- **Matriz de precios por material:** compra (retoma) y venta (mostrador) por gramo, con margen calculado, fecha de vigencia, fuente y responsable. **Historial completo**: cada cambio es un registro nuevo.
- **Autocálculo por pureza:** a partir del precio del oro 24K, calcula todas las leyes con un margen de retoma y otro de mostrador. **Un 0% es un valor válido.**
- Actualizar un solo material o toda la matriz de una vez.
- **Aviso de tarifa vieja:** antigüedad máxima configurable antes de pedir autorización para vender sin conexión.
- F3: **precio spot en vivo**:
  - oro y plata en USD por onza y TRM, convertidos a COP por gramo,
  - indicador de *valor de respaldo* que impide aplicar precios no confiables.

## 4. Reglas de precio por gramo — F1 (J + A)
- **Método de precio por pieza:**
  - *por gramo* (peso del metal × precio del gramo de su material),
  - *por gramo más hechura*,
  - *precio fijo*.

  Las piedras van por quilate o por unidad.
- **Regla por defecto de la empresa:**
  - hechura incluida en el gramo ("gramo hecho") o sumada aparte,
  - piedras descontadas del peso o pesadas con el metal,
  - **redondeo del precio final** a $1, $10, $100, $500 o $1.000.
- **Recálculo automático:** al cambiar la tarifa de un material se recalculan las piezas por gramo de ese material.
  - Se informa cuántas piezas cambiaron y cuántas no se tocaron por no tener peso.
  - Queda historial del recálculo: material, gramo anterior y nuevo, piezas actualizadas y responsable.
- **Convertir piezas de precio fijo a por gramo** en lote, por material o categoría, con una vista previa de la variación.
- **Precio congelado al vender:** cada ítem vendido guarda el desglose (metal, hechura, piedras, impuesto) y la tarifa usada.

## 5. Inventario y catálogo de joyas — F1 (J + A)
- **Datos de la pieza:**
  - código de barras único,
  - nombre o descripción, categoría y marca,
  - material y ley,
  - **peso bruto y peso neto del metal**,
  - piedras o gemas, mano de obra,
  - método de precio y precio de venta,
  - fotos y notas.
- **Ubicación:** sede y **vitrina o ubicación** dentro de la sede.
- **Tipo de existencia:** pieza única (cantidad 1) o mercancía por cantidad (cadenas por metro, estuches, insumos).
- **Estados:** disponible, reservada (apartado o venta en curso), vendida, en taller, en consignación, en tránsito entre sedes, de baja.
- **Movimientos:** solo se editan o eliminan piezas disponibles. Los traslados entre sedes se hacen con conexión.
- Búsqueda y filtros (metal, categoría, sede, estado) con paginación.
- **Etiquetas:** individuales o por lote, en formatos *cola de rata* 80×12, *mariposa* 60×15 y *rectangular* 30×20.
- **Importar y exportar Excel.**
- El peso puede venir de una **balanza digital**. La lectura la hace la interfaz; el backend recibe el valor.

## 6. Punto de venta (POS) — F1 (J + A + P)
- Carrito con **varias piezas**, cliente (opcional o "consumidor final") y vendedor.
- **Formas de pago:** contado o crédito. **Medios de pago:** efectivo, tarjeta, transferencia, Nequi y mixto, con vuelto.
- Descuento por ítem o total, con permiso según el rol.
- **Idempotencia:** el reintento de una venta no la duplica (ya implementado).
- Reserva de la pieza al agregarla al carrito cuando hay conexión.
- **Comprobantes:**
  - F1: tiquete POS de 80 mm y A4.
  - F2: **factura electrónica DIAN** y **documento equivalente POS** vía proveedor tecnológico, con contingencia sin conexión.
- Anulación con motivo y permiso. Devoluciones.
- Funciona **sin conexión** en las cajas (ya implementado para una pieza).

## 7. Caja y turnos — F1 (J + P)
- **Cajas o monederos** por sede: caja física, cuentas bancarias, Nequi.
- **Turno:** apertura con base, ingresos y egresos, cierre con arqueo y diferencia.
- Todo cobro (venta, abono de apartado, abono de taller) entra a una caja del turno abierto.

## 8. Compras y retoma de oro — F1 retoma / F2 compras (J + P)
- **Retoma (comprar a un particular):**
  - material y ley, peso, precio de retoma vigente o ajustado con permiso,
  - cliente identificado y comprobante.
  - Genera un movimiento de gramos de entrada y **dispara las reglas de cumplimiento** (§16).
- **Compra a proveedores:** piezas o metal con sede, proveedor, cotización del día y soporte (factura escaneada); entra al inventario.

## 9. Plan separe / apartados — F2 (J)
- **Apartado:**
  - sede, cliente, joya (queda **reservada**), valor total,
  - abono inicial que entra a una caja,
  - **fecha límite de retiro** (hora de Colombia) y observaciones.
- **Abonos** con caja, número de comprobante y notas. Atajos de 50% y 100%.
- **Estados:** activo, completado (se convierte en venta), cancelado (con motivo y política de devolución) y vencido.
- Comprobantes de 80 mm y A4. Cobro por WhatsApp (F3).

## 10. Taller y sobres de trabajo — F2 (J)
- **Catálogo de servicios de orfebrería:**
  - precio al cliente, costo del orfebre y margen,
  - tiempo estimado en días hábiles,
  - descripción, fotos, activo o inactivo.
- **Sobre de trabajo:**
  - cliente y servicio,
  - material y ley, **peso de la joya recibida**, **metal entregado al orfebre**,
  - descripción, valor, abono y fecha de entrega.
- **Estados:** recibido → en orfebre → listo → entregado.
- **Balance de metal y merma real** al terminar:
  - se registran el peso de la joya terminada y las limallas devueltas,
  - se compara con la **merma máxima tolerada** configurada.
- **Entregar y facturar:** se agregan servicios o productos y se emite tiquete POS o factura electrónica.

## 11. Cotizador de piezas a medida — F2 (J)
- Parte del catálogo o de una pieza personalizada.
- **Datos del cálculo:**
  - categoría, material y ley, precio del gramo, **peso estimado**,
  - hechura fija o por gramo, **merma de taller %**,
  - piedras y su costo, **margen comercial %**, estuche y garantía,
  - **vigencia** en días hábiles.
- Genera un **documento de cotización** (PDF) para un cliente.
- Puede **pasar a taller** como un sobre de trabajo.
- F3: envío por WhatsApp.

## 12. Bóveda y consolidado de metales — F2 (J + P, sobre el kardex)
- **Bóveda:** por metal y ley muestra piezas, peso bruto, **peso fino** (en g, kg u onza troy), **valor a precio spot** y **valor a precio de vitrina**. Filtros por sede, vitrina y tipo (metales preciosos o gemas).
- **Consolidado diario por metal:** saldo inicial, entradas, gramos vendidos, valor vendido, $/g promedio, saldo al cierre y cuadre. Detalle día por metal y **kardex**. Cierre del día. Exportar a Excel.
- **Historial de ventas por metal:** filtros por fechas, sede, metal, vendedor, cliente, tipo de documento (POS, electrónica, cotización) y estado (activa, a crédito, anulada). Muestra los gramos vendidos por metal.

## 13. Fundición y merma — F3 (J)
- **Lote de crisol:** material y ley, fecha, **entrada al crisol (g)**, **granalla obtenida (g)**, merma % calculada y notas.
- Alerta si la merma supera la **tolerancia de fundición** configurada. Movimientos de gramos de salida y entrada.

## 14. Consignaciones — F3 (J)
- Mercancía entregada a un **consignatario** con plazo.
- Se lleva lo pendiente por liquidar y los anticipos.
- **Estados:** abierta, parcial, liquidada, anulada y vencida.
- Las piezas quedan en estado "en consignación".

## 15. Certificados de autenticidad con QR — F3 (J)
- **Datos del certificado:** joya, material y ley, **peso certificado**, talla o longitud, gemas, titular y fecha.
- Código único y **QR que apunta a una página pública de verificación**. PDF imprimible.

## 16. Cumplimiento LA/FT (UIAF / SAGRILAFT) — F2 base / F3 completo (J)
> Confirmar con contador o abogado qué obligaciones aplican a cada joyería según su tamaño y actividad.
- **Debida diligencia (KYC)** de clientes y proveedores de metal:
  - tipo de persona, **condición PEP** (cargo y entidad),
  - **origen declarado del metal y de los fondos**,
  - nivel de riesgo (bajo, medio, alto, crítico), soportes,
  - **vigencia anual**.
- **Señales de alerta automáticas:** montos en efectivo sobre umbral, frecuencia inusual, KYC vencido, PEP.
- **Gestión de alertas:** pendiente → operación inusual → **escalada a ROS** o descartada con justificación, con decisión del oficial de cumplimiento.
- **Reportes periódicos** (mes y año) en los formatos que exija la UIAF (SIREL) y la matriz de riesgo.

## 17. Dashboard — F1 básico / F2 completo (J + A)
- Ventas del día y número de facturas, más una **vista limitada para el cajero** (solo el día).
- **Inventario valorizado** al precio de hoy, piezas en stock y gramos por metal (fino y comercial).
- Taller en proceso, merma promedio frente a la tolerancia, distribución de metales y cotización del día.
- Filtro por sede o todas las sedes.

## 18. Configuración — F1 (J)
- Regla de precio por defecto (§4).
- Merma máxima tolerada en taller y en fundición.
- Formato de etiqueta.
- Antigüedad máxima de la tarifa sin conexión.
- Datos de la empresa para comprobantes.

## 19. Notificaciones — F3 (A + J)
- Envío por WhatsApp de factura, cotización o cobro de apartado.
  - Al inicio con un enlace `wa.me` y el texto prellenado.
  - Luego con la API de WhatsApp Business.

## 20. Planes y suscripciones — F3 (A), solo si se vende como SaaS
- Límites por plan: sedes, usuarios, piezas. Modo de solo lectura al vencer el plan.

## 21. Sincronización sin conexión — F1 (P, base ya implementada)
- Cola de salida con idempotencia y conflicto por pieza (hecho).
- Pendiente:
  - bajar **solo cambios** (cursor por versión) y solo el **inventario de la sede** del dispositivo,
  - sincronizar las nuevas entidades de F1: caja, retoma, ventas con varios ítems y terceros.

---

## Cambios que esto implica en lo ya construido
1. **Tarifa por material (ley)** en lugar de por metal base con pureza: la matriz de Jeloda fija precio por cada ley (24K, 18K, 925…). Se mantiene el autocálculo desde 24K como ayuda.
2. **Venta con varios ítems y pagos** en lugar de una pieza por venta.
3. **Pieza con peso bruto y peso neto**, categoría, sede, ubicación y método de precio.
4. **Kardex de gramos** como tabla central desde F1.

## Orden propuesto para la fase 1 del backend
1. Organización, usuarios, roles, dispositivos y seguridad (§1).
2. Materiales y matriz de tarifas con historial y autocálculo (§3), más configuración (§18).
3. Inventario completo y reglas de precio por gramo con recálculo (§4–§5).
4. Kardex de gramos (núcleo).
5. Caja y turnos (§7), y POS con varios ítems, pagos y tiquete (§6).
6. Retoma (§8) y terceros básicos (§2).
7. Dashboard básico (§17) y auditoría.
8. Sincronización de todo lo anterior (§21).
