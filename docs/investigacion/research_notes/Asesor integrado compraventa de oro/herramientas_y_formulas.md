# Herramientas y fórmulas de apoyo a la decisión en compra de oro (casas de empeño, compradores de chatarra, joyerías, refinerías)

Alcance: inventario de funciones (calculadoras, recomendaciones, alertas, KPIs, pronósticos) de productos existentes y las fórmulas detrás, como inspiración para un "asesor integrado" basado en reglas para un POS colombiano de compra de oro (solo efectivo, unidades castellano/tomín). Solo ideas: no se copió código.

Nota metodológica: la documentación pública de los grandes proveedores de software de empeño (Bravo, PawnMaster/Data Age) es casi pura mercadotecnia; no publican fórmulas. Las fórmulas más concretas vienen de calculadoras de consumo, de tarifas de refinerías y de la prensa del sector joyero. Se marca como "Inferencia" todo lo que no está explícito en una fuente.

## 1. Productos existentes y funciones de decisión de compra que ofrecen

### Takeaway
Ningún producto encontrado ofrece un "asesor" integral: el software de empeño cubre precio spot con marca de tiempo, cálculo de fundición en el tiquete, periodos de retención y fórmulas de liquidación configurables; las apps de bolsillo cubren el porcentaje de pago sobre fundición y el margen "secreto"; las refinerías publican porcentajes pagables y cargos. La combinación (precio máximo por margen objetivo + lote + liquidación esperada + alertas) es un hueco real.

### Cited Findings
**Software de empeño / compraventa**
- PawnSmarts (pawn-software.com): precios spot de oro, plata, platino y paladio "obtenidos bajo demanda y con marca de tiempo" para conocer la base de compra; fundición calculada "Spot × peso × pureza, en vivo en el tiquete"; preajustes de pureza de 24K a 10K, plata .925 y moneda .900; lectura de peso desde báscula conectada en dwt, gramos u onzas troy, con peso de piedras registrado aparte; fecha de retención que "viaja con el artículo y bloquea la venta en caja hasta que vence"; reporte automático a LeadsOnline al guardar el tiquete; formularios para barras, monedas, "bolsas de plata junk y chatarra/joyería rota"; desde US$89/mes. No describe porcentaje de pago, alertas, seguimiento de refinería ni de sobreescrituras — [PawnSmarts](https://pawn-software.com/gold-buyer-reporting-software.htm)
- Pawn Tracker: sistema configurable de "screen scraping" para capturar precios en vivo de la fuente web que se elija, con frecuencia configurable y solo en horario de mercado; permite "trabajar siempre con el precio spot más favorable para su negocio" o fijar uno propio para tratos especiales; fórmulas de liquidación "configurables por producto, por tipo de cliente y por tipo de metal"; bonificaciones como % por producto o % del total del tiquete; seguimiento de retención (ej. "9 días"), qué está retenido y cuándo queda libre; cálculo de valor de mercado al momento de vender; para refinerías/consolidadores: clientes recurrentes, peso de entrada y peso final, pérdida en fundición (melt loss), etiquetas con código de barras por bolsa de inventario — [Pawn Tracker FAQ](https://www.pawntracker.com/faq.php)
- Bravo: no se encontró módulo documentado de compra de oro/chatarra. Reseñas de usuarios mencionan que el manejo de chatarra de oro y plata es un punto débil, piden reclasificar bullion para acceder al "cubo" de reciclaje de chatarra y su contabilidad, y que el usuario puede "fijar nuestros propios parámetros para comprar y prestar" — [Capterra Bravo](https://www.capterra.com/p/161834/Bravo/reviews/?page=2); [SoftwareConnect](https://softwareconnect.com/products/bravo-pawn-systems)
- PawnMaster (Data Age): un comunicado sobre la integración Quick Quote menciona la capacidad de fijar un precio spot diario del oro para cotizaciones de joyería consistentes; no se halló módulo de chatarra documentado — [Data Age PRWeb / búsqueda](https://www.prweb.com/releases/2016/05/prweb13437209.htm) (detalle obtenido del resumen de búsqueda, no verificado en el comunicado completo)

**Apps de calculadora para compradores**
- Mastermelt: permite "fijar un margen de compra secreto" en su calculadora de metales — [App Store Mastermelt](https://apps.apple.com/la/app/mastermelt/id586990803)
- Melt Value Calculator: herramienta de pago de comerciante que estima la oferta como % ajustable de la fundición, entre 70 % y 100 % — [App Store](https://apps.apple.com/us/app/id6758715799)
- Scrap Gold Pro: totaliza pesos por kilataje y permite cambiar el % de pago — [App Store](https://apps.apple.com/us/app/scrap-gold-pro/id1410438420)
- Gold Silver Pricer: muestra precio justo, precio de compra y precio de venta con un % por encima/debajo del valor justo; peso en gramos, onzas o pennyweight — [App Store](https://apps.apple.com/us/app/id1141423986)
- Karat Kalculator (Mid-States Recycling, refinería): obtiene el precio del oro al abrir; el usuario ingresa peso por cada kilataje; muestra "valor neto estimado del lote de refinación menos cargos asociados"; está construido para "imitar las recuperaciones de cada grado de oro" según datos históricos, que indican que la chatarra promedia "aproximadamente ½ kilate por debajo de su sello"; liquidación final según fundición y ensayo reales menos cargos; solo para clientes comerciales con licencia — [App Store Karat Kalculator](https://apps.apple.com/app/id433835471)

**Software de joyería (mercado indio, "old gold")**
- BUSY: "Old Gold Purchase Entry", cálculo de valor de metal y deducciones con ajuste automático de factura en canjes, "Purity Adjustment (22K/18K)", "Deduction (Melting Loss)", "Date-wise Gold Rate Tracking"; no lista alertas ni reportes específicos de oro usado — [BUSY](https://busy.in/accounting-software/jewellery-shop/)
- Complemento ERPNext (ECOSIRE): documento "Old Gold Receipt" que registra peso devuelto, pureza evaluada y deducción, acreditado a la tarifa de compra del día y neteado contra la factura — [ECOSIRE](https://ecosire.com/apps/erpnext/erpnext-jewellery-bullion) (vía resumen de búsqueda)
- GoldMatrix lista contabilidad de metal con canje de "Old Gold" y manejo de "Girvi" (empeño) — [G2 GoldMatrix](https://www.g2.com/sellers/gold-matrix) (vía resumen de búsqueda)

**Refinerías (lado de liquidación)**
- ABC Refinery (Australia): al recibir, pesa y hace "Indicative XRF Analysis", pero el ensayo de ABC es el único determinante del resultado final; a pedido del cliente fija el precio del contenido fino esperado al recibir ("Lock-in"), con posible cargo diario de "roll fee" hasta el outturn; si el spot sube y el fino resulta menor que el fijado, el cliente debe la diferencia; puede dar un anticipo basado en XRF y peso recibido; liquidación = ensayo menos cargos, anticipos o penalidades; lote mínimo 1 kg / máximo 300 kg — [ABC Refinery Terms](https://www.abcrefinery.com/media/76057/abc-refinery-refining-terms-01012020.pdf)

### Inferences
- Patrón común: (a) precio de referencia con marca de tiempo, (b) pureza por preajustes, (c) % de pago configurable, (d) retención que bloquea venta, (e) peso de entrada vs peso final en refinería. Ninguno documenta "precio máximo dado margen objetivo" ni alertas de desviación; es espacio para diferenciarse.
- La idea de Pawn Tracker de fórmulas por tipo de cliente y bonificaciones porcentuales es trasladable a un POS colombiano (ej. cliente recurrente/minero/joyero).

### Gaps
- No se obtuvo documentación técnica de Bravo, PawnMaster, Jewellosoft ni "Aurum"; sus funciones de compra de oro no están públicamente descritas.
- No se encontraron demos en video revisadas (YouTube) por límite de herramientas.

## 2. Fórmulas

### Takeaway
La fórmula base es universal: fino = peso × pureza; fundición = fino × precio; oferta = fundición × % de pago. Las refinerías liquidan sobre fino ensayado × % pagable × precio de una fecha acordada, menos cargos por onza fina, cargos por lote y mínimos. Con eso se derivan precio máximo, punto de equilibrio y utilidad por lote.

### Cited Findings
- Fundición: peso (g) ÷ 31,1034768 × pureza × spot por onza troy; pureza = kilates/24 — [resumen de búsqueda sobre calculadoras, ej. meltvalue.com](https://meltvalue.com/); [JCK](https://www.jckonline.com/article-long/jewelers-cashing-in-on-otc-gold) ("gram weight × purity × that day's spot price"; ejemplo: 100 g de 18k contienen 75 g ≈ 2,65 oz)
- Oferta estimada: peso × pureza × spot × % de pago (ej. 14K: peso × 0,583 × spot × 0,80); pago esperado ≈ fundición × % − cargo de refinación; ejemplo: lote de US$300 a 90 % con cargo de US$25 = US$245 vs 80 % sin cargo = US$240; valor por defecto 85 %; purezas 24K 99,99 %, 22K 91,67 %, 18K 75 %, 14K 58,33 %, 10K 41,67 % — [goldprice.live](https://goldprice.live/calculator/scrap-gold)
- Rangos de % de pago sobre fundición por tipo de comprador: refinadores en línea 85–95 %, joyeros y numismáticos 75–90 %, casas de empeño y quioscos 50–75 % — [goldprice.live](https://goldprice.live/calculator/scrap-gold). Refinadores grandes (Hoover & Strong, Elemetal, Dillon Gage, Noble Metal Refining) pagan 97–99 % del spot; joyeros añaden márgenes del 20–40 % del valor por transacción; algunas casas de empeño pagan "60 a 70 %" — [JCK](https://www.jckonline.com/article-long/jewelers-cashing-in-on-otc-gold). Otra cifra: pagos de empeño reportados ~40 % del valor de mercado o 20–56 % — [The Alloy Market](https://thealloymarket.com/scrap-gold-price-at-a-pawn-shop-today/) (fuente con interés comercial; cifras divergentes entre fuentes)
- La oferta como % de fundición debe cubrir refinación, ensayo, envío, seguro, arriendo, utilidad y el riesgo de que el spot baje entre la compra y la liquidación; ejemplo: 85 % de US$945 = US$803 — [goldgramprice guide](https://goldgramprice.pages.dev/learn/how-gold-buyers-calculate-offers) (vía resumen de búsqueda)
- Liquidación de refinería (fórmula de un blog de bullion): peso de liquidación × finura ensayada × precio de fecha acordada × % de accountability − cargos — [Bullion Trading LLC](https://bulliontradingllc.com/blog/how-gold-refining-works/) (página devolvió 403; fórmula tomada del resumen de búsqueda)
- Tarifa real (Mid-States, oro de joyero): pagable 98 % del oro ensayado (98,5 % si el lote supera 30 oz troy de fino), plata 95 %, Pt/Pd 85 %; fundición/ensayo US$1,00/oz troy con mínimo US$200 por lote; liquidación final 4–6 semanas — [Mid-States Recycling](https://www.midstatesrecycling.com/refining_schedule/karat-gold-platinum-group-metals)
- Tarifa barreduras (Mid-States): oro US$5,00 por onza fina accountable; procesamiento/ensayo US$2,00/lb con mínimo US$200 — [Mid-States sweeps](https://www.midstatesrecycling.com/refining_schedule/sweeps-buffings-polishings) (vía resumen de búsqueda)
- Pérdida: la chatarra promedia ~½ kilate bajo el sello — [Karat Kalculator](https://apps.apple.com/app/id433835471); menor kilate = más aleación = más pérdida; se cita ~1 % de pérdida estándar para oro — [resumen de búsqueda, DEV Community](https://dev.to/miles_carter/how-refining-fees-are-calculated-and-what-youre-really-paying-for-2m2g) (fuente débil)
- Disputas: Umicore da 15 días desde la recepción de la liquidación para disputarla — [Umicore guideline](https://jim-ca.umicore.com/storage/jim_ca/guideline-for-resolving-refining-settlement-discrepancies-v07022024-final-.pdf); Asahi usa "límite de división": si los ensayos de cliente y refinería caen dentro de una banda, se liquida con el promedio — [Asahi / LBMA](https://cdn.lbma.org.uk/downloads/Events/Speeches-AR21/Dave-Murray-Asahi-Refining-Canada-Ltd.-Canada.pdf) (vía resumen de búsqueda)
- Flujo de caja: algunas refinerías anticipan 60–80 % al recibir; hasta dos semanas para el pago; conviene fijar el precio al enviar el lote ("lock in the gold price when you call in a batch"); cuidado con cargos por quitar piedras, pesos mínimos y "lot fees" — [JCK](https://www.jckonline.com/article-long/jewelers-cashing-in-on-otc-gold); ABC ofrece lock-in con roll fee diario y anticipo sobre XRF — [ABC Refinery](https://www.abcrefinery.com/media/76057/abc-refinery-refining-terms-01012020.pdf)
- Colombia: Banco de la República publica el precio de compra por gramo con equivalencias castellano = 4,6 g, tomín = 0,575 g, real = 0,287 g; redujo el descuento sobre el precio internacional del 8 % al 5 % desde el 29/11/2021 (vigencia actual no verificada) — [BanRep](https://www.banrep.gov.co/en/node/56726) (vía resumen de búsqueda; la página bloqueó el acceso automatizado)

### Inferences (fórmulas derivadas para el asesor; no aparecen literalmente en las fuentes)
- Fino (g) = peso_bruto − peso_piedras, × pureza_efectiva, donde pureza_efectiva = (kilates_declarados − castigo_kilates)/24 (castigo ~0,5 k según Mid-States).
- Retorno esperado de refinería por gramo fino (COP) = precio_ref_COP/g × %pagable − cargo_refinación_por_g_fino; por lote: Σ fino × precio × %pagable − max(cargo_ensayo × oz, mínimo_lote) − envío/seguro.
- Precio máximo por gramo de pieza (margen objetivo m sobre retorno): P_max = (retorno_esperado_por_g_pieza) × (1 − m) − costo_fijo_por_transacción/peso. Equivalente: % de pago máximo = (1 − m) × %pagable × (1 − pérdida).
- Punto de equilibrio: precio de compra por g = retorno_esperado_por_g_pieza (m = 0).
- Colchón por riesgo de precio: m_total = m_base + σ_diaria × √(días_hasta_fijar_precio) × z (siguiendo la regla de JCK "más días de retención, más margen"). Es un modelo propuesto, no tomado de una fuente.
- Utilidad por lote = liquidación_real − Σ pagado a clientes − cargos; comparar contra estimado para calibrar pérdida por kilate.
- Requerimiento de caja = Σ compras esperadas hasta la próxima liquidación − anticipos esperados (60–80 % si la refinería anticipa).
- Unidades: castellano = 4,6 g y tomín = 0,575 g (8 tomines = 1 castellano); el POS debe mostrar ambos y el gramo, y aceptar ley en milésimas (ej. 750) además de kilates.

### Gaps
- No se obtuvo el texto completo de tarifas de una refinería colombiana ni el % pagable típico en Colombia.
- No hay cifra robusta de pérdida en fundición por kilate publicada (Mid-States la oculta en la app).
- Vigencia del descuento de BanRep (5 %) no verificada para 2026.

## 3. Alertas y analítica

### Takeaway
Los productos documentan pocas alertas de compra: el precio spot con marca de tiempo (base para "precio vencido"), bloqueo por retención, y reportes a policía. Alertas de desvío de precio, valores atípicos, sobreescrituras de empleado, RFM y pronóstico de caja no aparecen documentadas en software de oro; deben diseñarse desde principios generales.

### Cited Findings
- Precio spot obtenido bajo demanda y con marca de tiempo para trazabilidad de la base de compra — [PawnSmarts](https://pawn-software.com/gold-buyer-reporting-software.htm)
- Captura de precios solo en horario de mercado, con frecuencia configurable — [Pawn Tracker](https://www.pawntracker.com/faq.php)
- Una refinería fija precio "dealer normal" solo cuando uno de los mercados líderes está abierto y usa el bid en vivo de Kitco — [Gold Refinery of San Diego](https://www.sdgoldrefinery.com/dealersonly.html) (vía resumen de búsqueda)
- Bloqueo de venta en caja hasta vencer la retención; retenciones de hasta 30 días en algunos estados de EE. UU.; los refinadores suelen fijar precio a la fecha de recepción, por lo que una caída del spot durante la retención reduce el margen — [PawnSmarts](https://pawn-software.com/gold-buyer-reporting-software.htm); [JCK](https://www.jckonline.com/article-long/jewelers-cashing-in-on-otc-gold)
- Refinerías/consolidadores registran peso de entrada vs peso final y pérdida en fundición; clientes recurrentes — [Pawn Tracker](https://www.pawntracker.com/faq.php)
- Muchas calculadoras muestran solo spot, lo que sobrestima lo que paga un comprador — [The Alloy Market](https://thealloymarket.com/?p=11797) (vía resumen de búsqueda)
- La volatilidad reciente fue descrita como la más alta "en quizá 15 años" (anecdótico, foro) — [Collectors forum](https://forums.collectors.com/discussion/comment/13993599/)

### Inferences
- Alerta de precio vencido: tarifa del mostrador con antigüedad > N min o desviación |spot_actual − spot_de_tarifa|/spot_de_tarifa > umbral (ej. 1 %) ⇒ recalcular; sugerido por la práctica de marcas de tiempo y captura en horario de mercado.
- Atípicos: comparar precio/g pagado vs tabla del día por kilate (z-score por empleado), peso inusual vs historial del cliente, kilataje declarado vs resultado de prueba.
- Sobreescrituras: registrar % pagado real vs % recomendado, motivo codificado y empleado; reporte de tasa de sobreescritura por empleado (ver sección 4).
- Conciliación lote: (fino estimado − fino ensayado)/fino estimado por kilate y por empleado evaluador, para calibrar castigos.
- RFM y caja por día de semana, rotación (días desde compra hasta envío a refinería): no hay fuente específica del sector; son analítica estándar de retail.

### Gaps
- No se encontró documentación de alertas de atípicos, RFM ni pronóstico de caja en ningún software de oro/empeño.

## 4. Patrones de UX en el mostrador y fatiga de alertas

### Takeaway
No hay literatura UX específica del mostrador de oro; la evidencia sólida viene de soporte a decisiones clínicas: escalonar severidad (bloqueante / interruptiva con motivo codificado / informativa no interruptiva), mantener pocas alertas interruptivas, y auditar los motivos porque las razones codificadas no garantizan seguimiento.

### Cited Findings
- Estudio PLOS ONE 2013 (36 prácticas de atención primaria de Harvard, 2009–2011): tres niveles — Nivel 1 bloqueante (debe suspender para continuar), Nivel 2 interruptivo con anulación mediante razón codificada, Nivel 3 no interruptivo; 24.849 alertas, 60,2 % anuladas; 68,2 % de anulaciones apropiadas; de quienes dijeron "monitorearé", solo 35,5 % lo hizo; "Otro, sin texto libre" fue 16,1 % de los motivos; ocho fármacos generaron ~¾ de las alertas — [PMC3873469](https://pmc.ncbi.nlm.nih.gov/articles/PMC3873469)
- Diseño ambulatorio que limitó alertas interruptivas a severidad crítica/alta: de 18.115 alertas, 29 % fueron interruptivas y 67 % de ellas aceptadas; motivos de anulación obligatorios — [resumen de búsqueda, estudios PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC4187095) (cifras vistas en extractos, no verificadas en texto completo)
- Con umbral demasiado bajo, médicos anularon 91,2 % de alertas de alergia y 89,4 % de interacciones de alta severidad (Weingart et al., citado en otro artículo); la fatiga parece venir más de alertas interruptivas no críticas que del tiempo, pues la mayoría se cerraban en < 3 s — [resumen de búsqueda PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC7646870) (cita secundaria)
- La revisión sistemática concluye que el diseño de interacción y la adaptación por rol pueden reducir la fatiga — [PMC7101499](https://pmc.ncbi.nlm.nih.gov/articles/PMC7101499) (vía resumen de búsqueda)
- Patrón "margen secreto": el comprador ve el margen pero no el cliente — [Mastermelt](https://apps.apple.com/la/app/mastermelt/id586990803); patrón de tres cifras (justo / compra / venta) — [Gold Silver Pricer](https://apps.apple.com/us/app/id1141423986)

### Inferences
- Traducción al POS: semáforo por línea (verde dentro de tabla; ámbar si el % pagado supera el recomendado pero no el máximo de equilibrio, requiere motivo codificado de 1 toque; rojo bloqueante si supera el punto de equilibrio o la tarifa está vencida, requiere PIN de supervisor).
- Mantener interruptivas solo en rojo; ámbar como pista en línea; métricas de "tasa de anulación por regla" para depurar reglas ruidosas (si una regla se anula >80 %, revisar umbral).
- Motivos codificados cortos + texto libre opcional; revisar seguimiento (lección del 35,5 %).
- Mostrar al empleado el precio máximo y el margen en una vista que el cliente no vea (patrón "margen secreto").

### Gaps
- No se encontró estudio de UX propio del sector de compra de oro/empeño.

## 5. Evidencia de impacto en el negocio

### Takeaway
Solo hay evidencia anecdótica/vendedora: comprar oro aumenta la rentabilidad de joyerías; no se encontró evidencia cuantitativa de que herramientas de apoyo a la decisión reduzcan pérdidas.

### Cited Findings
- Un consultor estima un aumento de rentabilidad de 20–40 % en tiendas que compran oro frente a las que no, "todo lo demás igual"; sugiere escalar a partir de ≥100 g/mes — [JCK](https://www.jckonline.com/article-long/jewelers-cashing-in-on-otc-gold)
- Una joyería obtuvo el 15 % de sus ingresos 2025 del oro OTC, que "fue básicamente nuestro margen de utilidad del año" — [JCK](https://www.jckonline.com/article-long/jewelers-cashing-in-on-otc-gold)
- Pawn Tracker promete "un gran retorno inmediato de la inversión y una ganancia neta en cada tiquete" (afirmación de proveedor, sin datos) — [Pawn Tracker](https://www.pawntracker.com/faq.php)
- En CDS clínico, el escalonamiento por severidad logró 67 % de aceptación de alertas interruptivas — [resumen de búsqueda PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC4187095)

### Inferences
- El valor del asesor probablemente vendrá de (1) no pagar sobre el punto de equilibrio cuando el precio se mueve, (2) calibrar castigos por kilate con la conciliación de lotes, (3) controlar sobreescrituras; medir antes/después: margen bruto por gramo fino, % de lotes con diferencia > X % vs estimado, tasa de sobreescritura.

### Gaps
- No hay estudios independientes de impacto de software de compra de oro; ninguna asociación (NPA) con datos encontrados en el tiempo disponible.

## Aplicabilidad a Colombia (resumen)
- Unidades: castellano 4,6 g, tomín 0,575 g, real 0,287 g; BanRep publica precio de compra por gramo — [BanRep](https://www.banrep.gov.co/en/node/56726) (vía resumen de búsqueda). Inferencia: usar como referencia local el precio BanRep o el internacional × TRM con descuento, y mostrar equivalentes en castellano/tomín.
- Kilates: en Colombia es común 18 k (ley 750) y oro "nacional"/de mina de ley variable; inferencia: el castigo por kilate y la prueba de pureza deben ser parámetros, no fijos.
- Solo efectivo: el pronóstico de caja es más crítico que en EE. UU.; los anticipos de refinería (60–80 %) del JCK son la palanca de liquidez a considerar — [JCK](https://www.jckonline.com/article-long/jewelers-cashing-in-on-otc-gold).
- Retenciones/bloqueos y reportes a autoridades existen en EE. UU. (LeadsOnline, holds) — [PawnSmarts](https://pawn-software.com/gold-buyer-reporting-software.htm); su equivalente colombiano no se investigó aquí.
