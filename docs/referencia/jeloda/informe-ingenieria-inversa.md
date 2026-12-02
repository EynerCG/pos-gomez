# Jeloda: informe de ingeniería inversa

**Fecha:** 2026-12-01
**Estado:** análisis estático (APK) y dinámico (web) hechos. Falta Android en ejecución: no hay dispositivo.
**Regla:** sala limpia (ADR-006). Este informe describe **qué hace** Jeloda y **cómo está organizado**, con nuestras palabras. No contiene código de Jeloda y no se debe copiar nada de su código a `pos-gomez`.

## 1. Alcance y método

| Fuente | Cómo se obtuvo | Qué se hizo |
|---|---|---|
| Términos de servicio (jeloda.com/terminos-servicio, 3-jun-2026) | Página pública | Lectura. **No prohíben** la ingeniería inversa; un abogado debe confirmarlo. |
| APK Android v7.0.1 (`app.jeloda.com/descargas/jeloda-android.apk`, 40,6 MB, SHA-256 `172df3ff…8981`) | Descarga pública desde la página de inicio de sesión | Análisis estático con Python: inventario del ZIP, cadenas de los DEX, esquema Room y blueprints JSON. **No se instaló ni se ejecutó.** |
| App web (app.jeloda.com) | Sesión del usuario (en la otra sesión de trabajo) | Lectura de las 18 pantallas del módulo de joyería, sin crear ni modificar nada. |

**Límites que se respetaron:**
- No se probaron endpoints sin sesión.
- No se buscaron datos de otros clientes.
- No se intentó saltar ninguna protección.

## 2. Arquitectura de Jeloda

- **Web:** páginas servidas por PHP (cookie `PHPSESSID` y `csrf_token`), armadas con Vue 2, jQuery, axios y la plantilla comercial OneUI. Cada pantalla carga su propio JS (`/a/<modulo>/<pantalla>/apli/*.js`).
- **API:** `https://api.jeloda.com/v1/api/`, hecha en **Node.js con Express**. Los nombres de archivo de rutas (`apartado.routes.js`, `compliance.routes.js`, `precioMetal.routes.js`) confirman Express. Usa **socket.io** para tiempo real.
- **Android:** app nativa en **Kotlin + Jetpack Compose** (paquete `com.ondersoft.jeloda`, unas 20.000 clases). Usa Room (SQLite), Gson, ML Kit (lectura de códigos y OCR), Firebase y gráficos Vico.
- **Módulos "transpilados":** los módulos verticales (joyería, taller, spa, veterinaria, barbería, carnicería, hospedaje, tecnología, informes) **no están programados a mano en Android**.
  - Un generador interno (`TranspiladorWebAndroid`) lee la versión web y produce un *blueprint* JSON por módulo: pantallas, KPIs, columnas, formularios y endpoints.
  - El APK trae esos blueprints en `assets/modulos_generados/` y una pantalla genérica los dibuja.
  - El de joyería es de noviembre de 2026: 18 pantallas y 19 endpoints propios.
- **Otro producto del mismo equipo:** el APK también apunta a `api.jcflow.com.co` (paquetes públicos).
- **Observabilidad:** Sentry, PostHog, Microsoft Clarity y Google Analytics 4.

## 3. API del módulo de joyería

Solo hay 19 endpoints propios. El resto reutiliza los módulos generales de inventario, ventas, compras, facturación y terceros.

| Área | Endpoints | Qué hace |
|---|---|---|
| Precios del metal | `GET joyeria/precios/spot`, `POST joyeria/precios/sincronizar`, `GET joyeria/precios/estado` | Matriz de tarifas por ley (compra y venta por gramo, margen, fecha, fuente). "Sincronizar" recalcula toda la matriz desde el precio internacional con dos márgenes: retoma y mostrador. |
| Apartados | `POST/GET joyeria/apartados`, `GET …/:id`, `POST …/:id/abonos`, `…/:id/cancelar`, `…/:id/entregar` | Separe de una joya con abonos, cancelación y entrega. |
| Cumplimiento | `POST joyeria/compliance/debida-diligencia`, `GET …/debida-diligencia/:id_tercero`, **`POST joyeria/compliance/evaluar-compra`**, `GET …/alertas`, `POST …/alertas/:id/gestionar`, `GET …/sagrilaft/consolidado`, `GET …/sirel/ros/:id_alerta`, `GET …/sirel/aros`, `GET …/sirel/efectivo`, `GET …/sirel/anexo2` | KYC, evaluación de riesgo **antes de una compra**, alertas y reportes en formato SIREL (ROS, ausencia de ROS, efectivo, anexo 2). |
| Fundición | `GET/POST joyeria/fundicion` | Lotes de crisol. |
| Consignaciones | `joyeria/consignaciones` | Mercancía en consignación. |
| Configuración | `GET/POST joyeria/configuracion` | Ajustes del módulo y de la balanza. |

Endpoints generales que usa el módulo:
- **Compras:** `compras/get-compra-paginated`, `compras/get-compra-by-id/:id`, `compras/create-compra`, `compras/crear-compra-ocr`, `compras/documento-soporte`.
- **Inventario:** `inventario/get-inventario-pos-scroll`.
- **Ventas:** `ventas/create-venta`.
- **Facturación:** `facturacion/historial`.
- **Sedes:** `sucursals/get-all-sucursals-…`.

## 4. Pantallas útiles para una compraventa de oro

### 4.1 Precios del metal y precio por gramo
- **Columnas de la matriz:** tipo, metal o ley comercial, kilataje o pureza, **compra retoma $/g**, **venta mostrador $/g**, margen, última actualización.
- **Formas de actualizar:**
  - **Manual:** fecha de vigencia y fuente o referencia comercial.
  - **"En vivo":** con margen de descuento en retoma (%) y margen de mostrador (%).
- **Materiales de ejemplo en los filtros:** Oro 18K (750‰), Oro 24K (999‰), Plata 925, entre otros.

**Para nosotros:** confirma el hito 2 (tarifa por ley, historial, fuente, autocálculo con margen de retoma). Para comprar oro solo importa la columna de compra.

### 4.2 Compras ("compra-oro")
- **No es una pantalla especial de compra de oro.** Reutiliza el módulo general de compras con proveedores. El formulario de proveedor pide nombre o razón social, NIT o cédula, teléfono, correo y dirección.
- **La tarjeta de cada compra** muestra folio, nombre y cédula del vendedor, total, **precio de compra por gramo** y **peso neto**.
- **El módulo de compras general** también tiene **documento soporte DIAN** (compras a no obligados a facturar), **compra por OCR**, remisiones, cotizaciones y anulaciones.
- **No tiene:** pesaje por línea con descuento de piedras, ley declarada frente a ensayada, fotos de lo comprado, ni bloqueo por KYC dentro del flujo. La evaluación de cumplimiento existe como endpoint aparte (`evaluar-compra`).

**Para nosotros:** nuestra compra (hito 4) debe ser más rica que la suya. Además, el **documento soporte** es obligatorio cuando se le compra a una persona no obligada a facturar ⚖️, y no lo tenemos en la fase 1. Hay que decidir si sube de fase.

### 4.3 Fundición y merma
- **Datos de un lote:** metal o ley a fundir, fecha (hora de Colombia), **entrada al crisol (g)**, **granalla obtenida (g)**, merma % (automática o manual) y observaciones.
- **KPIs:** chatarra procesada, granalla producida, merma promedio del crisol y merma total en gramos.
- **No tiene:**
  - relación con las compras que entraron al lote,
  - ley ensayada,
  - venta del lote a la fundidora,
  - ganancia por lote.

**Para nosotros:** el hito 7 ya cubre todo eso. Ahí está nuestra diferencia.

### 4.4 Bóveda y consolidado
- **Bóveda** por metal y ley: piezas, peso bruto, **peso fino (g y kg)**, peso consignado, precio spot $/g, valor a precio spot y valor a precio de vitrina.
- **Consolidado:** por metal y ley muestra pureza, saldo inicial, entradas, gramos vendidos, $ vendido, $/g promedio, saldo al cierre y cuadre. Se filtra por fechas, sede y material. Tiene detalle de kardex.

**Para nosotros:** confirma el kardex de gramos finos como núcleo. Para una compraventa, el consolidado debe mostrar **gramos comprados** y gramos fundidos o vendidos a la fundidora, en vez de gramos vendidos en mostrador.

### 4.5 Cumplimiento LA/FT y UIAF
- **Debida diligencia por tercero:** nombre, documento, **origen declarado del metal**, estado de vigencia y si es PEP.
- **Alertas:** severidad, tipo de alerta y hallazgo, sujeto, monto, fecha de detección y estado.
- **Decisiones del oficial de cumplimiento:** `CONFIRMADA_INUSUAL`, `ESCALADA_ROS` o `DESCARTADA`. El motivo y la justificación son obligatorios.
- **KPIs:** alertas pendientes, debidas diligencias vigentes, **operaciones en efectivo ≥ $10 M en el mes** y días que faltan para el plazo del reporte SIREL.
- **Reportes:** ROS por alerta, ausencia de ROS, efectivo, anexo 2 y consolidado SAGRILAFT.

**Para nosotros:** muy útil para el hito 8. El umbral de $10 M es el que usa Jeloda, no una norma confirmada ⚖️. Lo dejamos configurable.

### 4.6 Apartados (lo más parecido a la retroventa)
- **Datos del apartado:** sede, cliente, joya, cantidad, valor total, abono inicial, **caja o monedero**, **fecha límite** (hora de Colombia) y observaciones.
- **Estados:** activo, completado, cancelado.

**Para nosotros:** la mecánica de abonos, fecha límite y caja sirve de referencia para la retroventa. Pero **Jeloda no tiene retroventa ni empeño**: no hay intereses, prórrogas, rescate ni paso del oro a propio al vencer. Eso es diseño nuestro (hito 5).

### 4.7 Otras pantallas
Vender (POS), calculadora o cotizador, catálogo de joyas, consignaciones, historial de ventas, sobres de taller, servicios, certificados con QR, y ajustes y balanza. No aplican a una compraventa de oro.

## 5. Cómo trabaja Jeloda sin conexión (Android)

Tablas Room relevantes:
- **`ventas_offline`:** id autoincremental, empresa, sede, **la venta completa como texto JSON**, fecha, estado y mensaje de error. Un *worker* (`VentaSyncWorker`) la sube cuando vuelve la red.
- **`ventas_draft`:** borradores de venta en JSON.
- **Copias locales para consulta:** inventario POS, terceros, monederos, sucursales, lotes y otras.

Conclusiones:
- **Solo las ventas funcionan sin conexión.** Compras, fundición, cumplimiento y todo el módulo de joyería necesitan internet: no tienen tablas locales.
- **Los IDs son enteros del servidor y no se ve clave de idempotencia.** Un reintento podría duplicar una venta, y dos dispositivos no pueden crear registros con identidad propia.
- **El dinero y las existencias se guardan como `REAL`** (punto flotante), así que pueden aparecer errores de redondeo.
- **La venta pendiente es un JSON opaco.** No se puede consultar ni validar con reglas de negocio mientras está en la cola.

**Para nosotros:** nuestra decisión local-first queda confirmada (ADR-003 y ADR-004):
- UUID v7 generados en el dispositivo,
- clave de idempotencia,
- dinero en centavos y peso en miligramos,
- las mismas reglas de dominio en la caja y en la nube,
- **compras y retroventas también sin conexión**.

Ahí le ganamos a Jeloda.

## 6. Cambios sugeridos al plan de la fase 1

1. **Documento soporte DIAN** para compras a personas no obligadas a facturar ⚖️. Decidir si entra en la fase 1. Hoy está en la fase 2.
2. **Evaluación de cumplimiento dentro de la compra:** antes de pagar, la compra se evalúa (KYC vigente, PEP, efectivo sobre umbral, RUCOM). Jeloda lo hace en un endpoint aparte; nosotros lo metemos en el caso de uso.
3. **Reportes SIREL** (ROS, ausencia de ROS, efectivo, anexo 2) como lista de salidas del hito 8.
4. **OCR de documentos** (cédula o factura) como idea para la fase 3.
5. **Retención en la fuente** en la compra ⚖️ (ver §7.3).
6. **Autocálculo de leyes en el dominio** con `Dinero`, no en la interfaz, y una sola pureza para el 24K (ver §7.2).
7. **Lectura de balanza** por puerto serie en la caja Tauri, con peso estable y entrada manual (ver §7.4).

## 7. Análisis dinámico de la web (2026-12-01, cuenta de prueba del usuario)

Solo se hicieron lecturas: peticiones `GET` de listado que la propia interfaz hace. No se guardó, creó ni borró nada. La cuenta es de prueba y tiene casi todo vacío (sin fundiciones, alertas ni apartados), así que de esas pantallas solo se ve la forma de las respuestas.

### 7.1 La web no usa la API de Express
- Cada pantalla web llama a su propio PHP: `apli/ajax_<pantalla>.php?action=…`, por ejemplo `listar`, `kpis_dashboard`, `listar_alertas`, `lookups` o `resumen_precio_gramo`.
- La API Express (`api.jeloda.com`) la usa sobre todo la app Android.
- Es decir, **hay dos backends con reglas duplicadas.** Es lo que nuestro diseño evita: un solo dominio para la nube y la caja.
- Las respuestas vienen siempre en un sobre `{status, data}`.

### 7.2 Precios del metal (lo más útil)
- **Materiales:** 18 en total. Oro 24K, 22K, 18K, 14K, 10K y 9K; plata 925, 999 y 800; platino, paladio, acero, cobre, aluminio, titanio, hierro, bronce y latón.
- **Datos de cada material:** código, nombre, kilate, pureza en milésimas, precio de compra por gramo, precio de venta por gramo, fecha de actualización y fuente. **Los precios llegan como texto decimal con 4 cifras** (por ejemplo `"310000.0000"`).
- **Precio internacional "en vivo":**
  - Devuelve USD por onza troy de oro, plata, platino y paladio, más la TRM, y de ahí calcula COP por gramo.
  - Ejemplo observado: oro a 3.609,3 USD/oz con TRM de 3.437,49 da 398.892 COP/g. Coincide con **USD/oz × TRM ÷ 31,1035**.
  - Trae una bandera `respaldo`, que indica si el dato viene de una fuente de respaldo y no del proveedor principal.
- **Autocálculo de leyes:** se hace **en el navegador**, no en el servidor.
  - Precio de venta de cada ley = precio del 24K × pureza.
  - Precio de compra = venta × (1 − margen de retoma). El margen por defecto es **12%**.
  - Redondea a pesos enteros con aritmética de punto flotante.
- **Datos de ejemplo de la cuenta:** la compra de cada ley es exactamente 24K × pureza (18K: 310.000 × 0,750 = 232.500).
- **Inconsistencia:** el 24K se guarda con pureza 999,9 pero se muestra como 1000‰.

**Para nosotros:**
- El hito 2 debe hacer el autocálculo **en el dominio**, con `Dinero`.
- La pureza del 24K tiene que ser una sola, sin un valor guardado y otro mostrado.
- Guardamos la fórmula USD/oz × TRM ÷ 31,1035 para la fase 3.

### 7.3 Compra de oro (web)
- **Cómo funciona:** es el carrito de compras general.
  - Se eligen productos del catálogo, cada uno con cantidad, precio y **peso**.
  - Arriba se ve un recuadro con la "cotización del metal (hoy)".
- **Datos para cerrar la compra:**
  - sede y proveedor,
  - tipo de documento: `FACTURA_POS`, `FACTURA_ELECTRONICA`, **`DOCUMENTO_SOPORTE`**, `REMISION` o `COTIZACION`,
  - forma de pago: efectivo o crédito, con días y vencimiento,
  - **monedero** (la caja de donde sale el dinero),
  - número de documento y observación,
  - **concepto de retención en la fuente**,
  - descuentos e impuestos (IVA e impuesto al consumo).
- **Crear el vendedor desde la compra:** se puede, con los datos DIAN completos (tipo de identificación, persona natural o jurídica, municipio, responsabilidades fiscales, CIIU).
- **Lo que agrega el script de joyería:** solo sincroniza la sede y conecta la **balanza**. **No llama a la evaluación de cumplimiento** ni calcula gramos finos o ley.

**Para nosotros:**
- Hay que agregar la **retención en la fuente** a la compra ⚖️ (por ejemplo, la compra de oro por particulares podría tener su propio concepto).
- El documento soporte se confirma como necesario.
- Nuestra compra por líneas, con ley, gramos finos y cumplimiento integrado, sigue siendo la diferencia.

### 7.4 Balanza digital
Jeloda lee balanzas desde el navegador con la **Web Serial API** (9600 baudios por defecto). Entiende los protocolos de las marcas más comunes (CAS/Toledo, Torrey, Dibal/Epelsa, Systel) y también un patrón propio.

Cómo trabaja:
- Solo acepta el peso **cuando está estable**: lo dice la balanza o se repite varias lecturas seguidas.
- Rechaza pesos en movimiento, sobrecarga o negativos.
- Tiene tara por comando o por software.
- Siempre se puede escribir el peso a mano.
- La configuración es por empresa y sede.

**Para nosotros:** es una buena idea para la caja. En Tauri se puede leer el puerto serie de forma nativa. El backend solo recibe el peso (§5 de la especificación).

### 7.5 Otras respuestas observadas (solo forma)
- **Fundición:** lista de fundiciones más KPIs (chatarra total, granalla total, merma total en g y merma promedio en %).
- **Cumplimiento:** KPIs con alertas pendientes, diligencias vigentes, **número y monto de operaciones en efectivo**, ROS escalados y **días que faltan para el reporte SIREL**.
- **Apartados:** KPIs con activos, completados, vencidos y saldo por cobrar.
- **Precio por gramo:** configuración (modo de hechura, modo de piedras, redondeo), materiales con conteo de prendas por gramo o fijas, y el historial de recálculos.
- **Bóveda:** listas de sedes y ubicaciones; genera un PDF del balance.

### 7.6 Lo que no se hizo
- **Android en ejecución:** no hay teléfono ni emulador conectado. Lo esencial de su modo sin conexión ya se ve en el esquema Room (§5).
- **Formularios de guardado:** no se abrieron ni se enviaron. Por ejemplo, `comprar.php` crearía registros en tu cuenta.
