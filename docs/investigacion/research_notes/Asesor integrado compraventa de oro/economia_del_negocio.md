# Economía del negocio de compraventa de oro en Colombia (2025–2026)

> Notas de investigación (corte: 3 dic. 2026). Toda cifra lleva su fuente. Lo marcado **[ESTIMACIÓN]** o **[CÁLCULO PROPIO]** no viene de una fuente; es derivación aritmética o inferencia. Muchas fuentes privadas (tarifas de fundidoras y C.I. de Medellín, márgenes de compraventas) **no publican** sus condiciones: eso se declara como vacío en cada sección.

## 1. ¿Cómo fija una compraventa el precio por gramo? (precio internacional, TRM, oro fino, descuento, unidades locales)

### Takeaway
El precio de referencia en Colombia es el internacional (LBMA, USD/onza troy) convertido a pesos con la TRM y a gramos de oro fino. El Banco de la República (BanRep) publica a diario un precio de compra con un 5 % de descuento sobre el internacional. El mercado privado formal paga entre 90 % y 93,5 % del internacional. En la cadena minera, cada eslabón (C.I., compraventa urbana, compraventa de cabecera municipal, comprador veredal) descuenta alrededor de un 5 % más, hasta llegar a cerca del 20 % por debajo de lo que paga la C.I. Las unidades tradicionales son el castellano (4,6 g), el tomín (0,575 g) y el real (0,287 g).

### Cited Findings
- BanRep publica cada día un precio de compra y otro de venta del gramo de oro y plata, calculados con el precio internacional de Londres (LBMA). — [BanRep, Compra y venta de metales preciosos](https://banrep.gov.co/es/banco/otros-servicios/compra-venta-metales-preciosos)
- Desde el 29 de noviembre de 2021, BanRep bajó del 8 % al 5 % el descuento de su precio de compra frente al precio internacional (comunicado del 26 nov. 2021). No encontré cambios posteriores, aunque tampoco hice una búsqueda exhaustiva. — [BanRep (EN)](https://www.banrep.gov.co/en/node/56726); [Valora Analitik](https://www.valoraanalitik.com/asi-se-calculara-precio-oro-colombia/)
- BanRep aclara que su precio es una referencia y no fija el precio del mercado. Con la Ley 9 de 1991 (art. 13) el mercado del oro es libre y el Banco actúa como "un agente más". — [Valora Analitik](https://www.valoraanalitik.com/asi-se-calculara-precio-oro-colombia/); [BanRep](https://banrep.gov.co/es/banco/otros-servicios/compra-venta-metales-preciosos)
- Precios BanRep por gramo, según los resultados de búsqueda (fragmentos de la página de BanRep, sin verificación directa porque la página bloqueó el acceso automático):
  - 01/12/2026: compra COP 390.059,52 y venta 410.588,97.
  - 6–8 nov. 2026: compra 405.532,77 y venta 426.876,60.
  - 30/07/2026: compra 391.791,27 y venta 412.411,86.
  — [BanRep](https://banrep.gov.co/es/banco/otros-servicios/compra-venta-metales-preciosos)
- Agregadores de precio "spot" en COP (no son precios de compraventa): Meltvalue, al 25/11/2026, da COP 409.725,67/g para 24k y 307.294,25/g para 18k, y aclara que cada compraventa o joyería fija su propio precio. — [Meltvalue](https://meltvalue.com/co/precio-del-oro); también [GoldPriceData 18K](https://www.goldpricedata.com/es/gold-rates/colombia/18K/) (~327.114 COP/g 18k el 6 ago. 2026)
- Mercado formal colombiano: paga entre el 90 % y el 93,5 % del precio internacional, "para cubrir trámites de exportación y costos asociados". Redes con dinero desde Venezuela (efectivo o cripto): 96 %–96,5 %. Nota del 26 jun. 2026. — [El Colombiano](https://www.elcolombiano.com/negocios/contrabando-oro-venezuela-sindicato-denuncia-colombia-FM38253897)
- Cadena de descuentos en oro minero, según entrevistas a la cadena (Bajo Cauca):
  - El gran productor accede al precio internacional.
  - Los compradores de grandes centros urbanos (Medellín, Bogotá) compran con hasta un 10 % de descuento frente a lo que paga la C.I.
  - El comprador de cabecera municipal descuenta un 5 % más, para un 15 % acumulado.
  - El comprador veredal (en moto, de contado) descuenta otro ~5 %, para un ~20 % total frente a la C.I.
  — [EConcept para BanRep, Resumen ejecutivo, ago. 2019 (dato antiguo)](https://www.banrep.gov.co/sites/default/files/publicaciones/archivos/resumen-ejecutivo-comercializacion-oro.pdf). La UPME lo retoma en 2024 y añade que los descuentos pueden ser mayores si el oro es de procedencia ilícita ("oro tipo B") — [UPME/ACM, Estudio dinámicas oferta-demanda oro 2024, p. 59](https://acmineria.com.co/wp-content/uploads/2024/01/Estudio_sobre_las_dinamicas_oferta_demanda_Oro_2024.pdf)
- Unidades tradicionales: castellano = 4,6 g, tomín = 0,575 g, real = 0,287 g. BanRep publica su precio también en estas unidades, "de uso común en las zonas mineras". — [Valora Analitik](https://www.valoraanalitik.com/asi-se-calculara-precio-oro-colombia/); [BanRep](https://banrep.gov.co/es/print/pdf/node/56726)
- Origen colonial de las unidades: 1 castellano = 2 pesos oro = 8 tomines = 96 granos; 1 tomín = 12 granos; 1 onza ≈ 6¼ castellanos. — [BanRep, cuadros oro colonial](https://www.banrep.gov.co/sites/default/files/paginas/lbr_colonial_cuadros4.pdf)
- Un barequero vende unos 35 g/mes (≈ COP 4 millones en ese momento). Las cuentas digitales tienen topes de ~COP 2,5 millones/mes, lo que empuja al pago en efectivo. — [El Colombiano, "Tras el oro turbio" (fecha probable 2020)](https://www.elcolombiano.com/especiales/tras-el-oro-turbio/dinero-de-oro-en-los-bancos)

### Inferences
- **[CÁLCULO PROPIO] Fórmula de referencia del gramo fino en COP:**
  `P_fino_COP/g = (Precio_LBMA_USD/oz troy ÷ 31,1035) × TRM`
  (31,1035 g por onza troy es la constante estándar).
- **[CÁLCULO PROPIO] Precio que paga la compraventa por gramo bruto:**
  `P_compra/g_bruto = P_fino_COP/g × ley_estimada × (1 − d)`
  - `ley_estimada` = milésimas / 1000 (18k = 0,750).
  - `d` = descuento de la tienda.
- **[CÁLCULO PROPIO] Comprobación:** 409.725 × 0,75 = 307.294. Coincide con el 18k de Meltvalue, así que los agregadores solo multiplican el 24k por la ley, sin descuento.
- **[CÁLCULO PROPIO] Equivalentes por unidad local:**
  - Precio por castellano = P_g × 4,6
  - Precio por tomín = P_g × 0,575
  - Precio por real = P_g × 0,287
  - El real publicado (0,287 g) es ≈ medio tomín (0,2875 g).
- **[ESTIMACIÓN] Rangos de `d` según el eslabón:**
  - Compraventa urbana que vende a una C.I.: necesita `d` total frente al spot de ~7 %–15 %, porque la C.I. le paga ~90–93,5 % y la compraventa debe dejar margen.
  - En zona minera: hasta ~20–25 % (cadena EConcept).
  - No hay fuente colombiana con un porcentaje "típico" publicado para joyería 18k. La OCU (España) halló que los compradores de oro usado pagaban en promedio ~75 % del valor real ([OCU](https://www.ocu.org/dinero/deposito-inversion/noticias/vendo-oro)). Es una referencia extranjera, no un dato colombiano.

### Gaps
- No obtuve la metodología oficial completa de BanRep: si usa el fixing AM o PM y qué TRM aplica. La página de BanRep bloqueó el acceso automático (protección anti-bots).
- No encontré tablas de precios publicadas por compraventas de Medellín o Bogotá con el porcentaje que pagan por 18k, 24k u oro de mina. Habría que sondear el mercado directamente (llamadas o visitas).

## 2. Quilatajes y purezas habituales; ley declarada frente a ley real

### Takeaway
La joyería fina colombiana es mayoritariamente de 18k (marcada 750). El oro de mina aluvial (barequeo) llega en polvo o pepita, a veces amalgamado o quemado, con ley variable e inferior a 1.000. BanRep compra solo oro aluvial "libre", sin fundir ni tratar químicamente. Las cifras precisas de ley típica del oro de aluvión colombiano no aparecieron en fuentes accesibles.

### Cited Findings
- Buena parte de la joyería fina en Colombia es de 18 kilates, marcada 750. — [Meltvalue](https://meltvalue.com/co/precio-del-oro) (agregador; resumen de búsqueda)
- BanRep solo compra oro y platino de producción nacional en "presentación aluvial libre", sin tratamientos físicos o químicos posteriores a la extracción. No compra oro fundido, tratado químicamente, de joyería, retal de joyería ni oro recuperado de procesos industriales. — [BanRep, Requisitos para venderle oro](https://banrep.gov.co/es/servicios/requisitos-para-venderle-oro-banco-republica-0)
- Liquidación de BanRep: se paga sobre el oro puro hallado tras el análisis del mineral. Las deducciones de fundición y ensayo se aplican en gramos del mineral según la ley: 0,3 % si la ley está entre 0,600 y 0,750, y 0,2 % si supera 0,750. Esto muestra que el oro de mina que recibe BanRep va desde ley 0,600 hacia arriba. — [BanRep, Liquidación y pago (mod. 8 ene. 2026)](https://banrep.gov.co/es/servicios/liquidacion-y-pago-del-oro-vendido-banco-republica)
- Proceso informal: extracción con dragas o retroexcavadoras, separación con motobombas o "cocos", tapetes, amalgamación con mercurio y quema de la amalgama para obtener el oro. — [EConcept/BanRep 2019](https://www.banrep.gov.co/sites/default/files/publicaciones/archivos/resumen-ejecutivo-comercializacion-oro.pdf)
- El refinado lleva el doré (barras de mina) de una pureza aproximada del 90 %–98 % a la pureza de joyería o inversión. Es una cifra general, no colombiana. — [StoneX Bullion](https://stonexbullion.com/es/blog/fundicion-del-oro/)
- Kitco solo puede determinar con precisión la pureza hasta 18k en sus pruebas. Paga como 18k la chatarra que da 18k pero no tiene sello o lo tiene ilegible. — [Kitco Refining T&C §3.2](https://online.kitco.com/help/Refining_Terms_Conditions.html)

### Inferences
- **[CÁLCULO PROPIO] Milésimas estándar:** 24k = 999,9 o 999; 22k = 916,7; 21k = 875; 18k = 750; 14k = 583 (585 en el sello); 10k = 417.
- **[ESTIMACIÓN]** Entre la ley declarada (sello 750) y la real de una pieza hay riesgo por:
  - soldaduras de menor ley;
  - partes huecas o rellenas;
  - enchapes;
  - piezas "bajas de ley".

  Por eso el comprador prudente valora a la ley medida y no a la sellada. Las fuentes no cuantifican este desvío para Colombia.

### Gaps
- No hallé fuentes con la ley típica del oro de barequeo por región (Chocó, Nariño, Bajo Cauca) ni datos sobre cuánto baja de ley el 18k "nacional" de mercado.

## 3. Métodos de prueba de pureza en mostrador

### Takeaway
La piedra de toque con ácidos es barata pero burda: solo ubica la pieza en un rango (10k, 14k, 18k, 22k). El XRF portátil o de mesa es no destructivo y, según los fabricantes, queda dentro de ±0,1–0,5 % del ensayo al fuego. El ensayo al fuego (copelación) es la referencia legal, pero destruye la muestra. Los refinadores liquidan con el ensayo de la barra ya fundida y homogénea, no con lecturas de piezas sueltas.

### Cited Findings
- El ácido "redondea" a la solución de prueba más cercana (14k, 18k, etc.). Detecta mal los enchapes si no se raya hondo y no identifica otros elementos de la aleación. — [Thermo Fisher, infografía](https://assets.thermofisher.com/TFS-Assets/CAD/Reference-Materials/infographic-noacidjewelry.pdf) (fabricante de XRF: posible sesgo)
- Método de la piedra de toque: se compara la raya de la pieza con agujas de quilataje conocido y se aplica ácido. La muestra debe tomarse lejos de las soldaduras. — [GIA, bench tip](https://www.gia.edu/bench-tip-use-the-touchstone-method-for-testing-purity-karat-gold); [Ganoksin](https://www.ganoksin.com/article/touchstone-method-testing-karat-gold-purity/)
- Precisión del XRF frente al ensayo al fuego:
  - Muestras grandes y planas: normalmente dentro de 0,1–0,2 % del valor al fuego.
  - Piezas pequeñas e irregulares: dentro de 0,5 % en peso.
  - El ensayo al fuego es el método más exacto y la base legal del contraste, pero es destructivo.

  — [Thermo Fisher, XRF vs fire assay](https://www.thermofisher.cn/blog/metals/how-accurate-is-portable-xrf-compared-to-fire-assay-for-gold-analysis); [App note Niton](https://assets.thermofisher.com/TFS-Assets/CAD/Application-Notes/niton-xrf-v-fire-assay-app-note.pdf) (fuente del fabricante)
- Otra guía sitúa la precisión realista del XRF en ±0,4 % con 10 s de medición y calibración estándar, y en ±0,2 % con calibración específica. No recomienda XRF portátil para oro laminado (gold-filled), barras ni bullion. — [OneStopNDT, abr. 2026](https://www.onestopndt.com/ndt-articles/portable-xrf-vs-fire-assay-for-gold-analysis)
- Los refinadores contrastan dos lecturas distintas: el XRF superficial de las piezas antes de fundir y el ensayo al fuego de la barra homogénea después. — [Bullion Trading LLC](https://bulliontradingllc.com/blog/how-gold-refining-works/)

### Inferences
- **[ESTIMACIÓN]** El XRF mide la superficie, así que un enchape grueso o un relleno puede engañarlo. Por eso, en la práctica, el XRF se combina con:
  - densidad (método hidrostático);
  - ácido sobre un rayón profundo.
- **[ESTIMACIÓN]** En oro de mina (polvo o amalgama) el XRF de piezas sueltas tiene poco sentido. Lo habitual es fundir primero y luego analizar el botón o la barra.

### Gaps
- No encontré precios de equipos XRF en Colombia, costos por ensayo al fuego en laboratorios colombianos ni datos de error del método hidrostático. Tampoco hay estudios independientes (no de fabricantes) con el error del ácido.

## 4. Fundición en la tienda: merma

### Takeaway
La única cifra publicada que encontré viene de un refinador extranjero (Kitco):
- Material puramente metálico sin piedras: ~1 % de merma.
- Material con piedras o partes no preciosas: más.
- Limaduras sucias o dentales: hasta 30 %.

En el oro de mina la merma sale de humedad, arenas y mercurio residual. BanRep descuenta en su liquidación 0,2–0,3 % "de fundición y ensayo", aparte del análisis de ley.

### Cited Findings
- Kitco (§8):
  - Material metálico sin gemas: ~1 % de pérdida en la fundición.
  - Con gemas u otros elementos no preciosos: mayor, sin rango dado.
  - Limaduras dentales: hasta 30 % según la contaminación.

  — [Kitco Refining T&C](https://online.kitco.com/help/Refining_Terms_Conditions.html)
- Las cadenas huecas y las piezas con piedras o partes de acero pierden más peso al fundir. — [Kitco FAQ venta de chatarra](https://online.kitco.com/faq/how-to-sell-scrap-metal) (vía resumen de búsqueda)
- Heraeus define el "peso de liquidación" como el peso tras sus procesos (pérdida por secado, fusión e ignición). — [Heraeus refining conditions](https://www.heraeus.com/dam/jcr:f2dcfd45-ea09-46e3-8800-6b045f16e94e/group/doc_group/services/gtc/general-terms-of-sale/2412--heraeus-precious-metals-gmbh-co-kg-refining-conditions-en.pdf)
- BanRep descuenta en gramos del mineral 0,3 % (ley 0,600–0,750) o 0,2 % (ley > 0,750) por fundición y ensayo. — [BanRep, Liquidación y pago](https://banrep.gov.co/es/servicios/liquidacion-y-pago-del-oro-vendido-banco-republica)
- La quema de la amalgama emite vapor de mercurio, lo que indica que el oro de mina puede llegar con mercurio residual. — [EConcept/BanRep 2019](https://www.banrep.gov.co/sites/default/files/publicaciones/archivos/resumen-ejecutivo-comercializacion-oro.pdf)

### Inferences
- **[CÁLCULO PROPIO] Cómo se mide:**
  - `merma % = (peso_bruto_entrada − peso_barra) / peso_bruto_entrada × 100`
  - El oro fino que se conserva es `peso_barra × ley_barra`.
  - La merma "real" en oro fino es la diferencia entre el fino estimado al comprar (Σ peso_pieza × ley_estimada) y el fino de la barra según el ensayo.
- **[ESTIMACIÓN]** Rangos orientativos:
  - Joyería limpia: ~0,5–2 %.
  - Joyería con soldaduras, piedras o mugre: 2–5 % o más.
  - Oro de mina húmedo o con mercurio: claramente mayor y muy variable.

  No hay fuente colombiana que los confirme.

### Gaps
- No encontré mediciones colombianas ni latinoamericanas de merma de crisol por tipo de material, ni de mercurio residual en oro de barequeo.

## 5. Venta a fundidoras, refinadoras y C.I.: cómo se liquida

### Takeaway
El modelo de liquidación habitual es:
`fino reconocido = peso de liquidación × ley del ensayo × % pagable`
Ese fino se paga al precio internacional menos un descuento, se restan las tarifas y, en Colombia, las retenciones (regalías, retención en la fuente, ICA).

Algunas referencias:
- Kitco: pago ~3 días hábiles, fundición y ensayo a USD 30 cada uno.
- BanRep: pago en 24 h, 4 % de regalías, retención en la fuente de 2,5–3,5 %.

No encontré condiciones publicadas de fundidoras o C.I. de Medellín.

### Cited Findings
- **Regla general del refinador:** el pago es el contenido fino por el % que acepta pagar ("accountability"). Un ejemplo da 98 %, porque el refinador retiene 2 % por pérdidas de proceso.
- **Escala por tamaño del lote** (cifras que el resumen de búsqueda atribuye a Kitco o Midstates; no verificadas en la página primaria):
  - 98 % para 1–30 oz troy;
  - 98,5 % para 30–79 oz;
  - 99 % para 80 oz o más.

  — [DEV/refining fees](https://dev.to/miles_carter/how-refining-fees-are-calculated-and-what-youre-really-paying-for-2m2g); [Midstates Recycling, karat gold scrap](https://www.midstatesrecycling.com/refining_schedule/karat-gold-scrap)
- Midstates cobra fundición y ensayo a USD 1,00 por oz troy, con mínimo de USD 200, para oro de quilates con metales del grupo del platino (PGM). — [Midstates](https://www.midstatesrecycling.com/refining_schedule/karat-gold-platinum-group-metals)
- **Kitco:**
  - Fundición de oro USD 30, ensayo USD 30.
  - Transferencia bancaria USD 40.
  - Cancelación USD 50.
  - Liquidación ~3 días hábiles desde que recibe el material.
  - Envíos grandes (más de USD 100.000 o más de 700 oz) se cotizan caso a caso.
  - No compra a personas naturales.

  — [Kitco Refining T&C](https://online.kitco.com/help/Refining_Terms_Conditions.html)
- Disputas: si el ensayo del cliente y el del refinador difieren, se usa un ensayo arbitral (umpire), y la liquidación final queda según ese ensayo si cae entre ambos. — [Umicore, guía de discrepancias 2024](https://jim-ca.umicore.com/storage/jim_ca/guideline-for-resolving-refining-settlement-discrepancies-v07022024-final-.pdf) (vía resumen de búsqueda)
- **BanRep como comprador** (referencia colombiana; solo oro aluvial libre):
  - Tarifa de refinación: gramos del peso inicial × $500.
  - Deducción de fundición y ensayo: 0,2–0,3 %.
  - Regalías: 4 % (oro y plata).
  - ICA: 1,104 % en Bogotá, 0,18 % en Medellín, 0,60 % en Quibdó.
  - Estampillas en Medellín: 3 × 0,40 %.
  - Retención en la fuente: 2,5 % para personas jurídicas y 3,5 % para naturales.
  - Si las ventas superan 3.500 UVT al año, el vendedor debe ser responsable de IVA.
  - Pago por transferencia en 24 h tras la factura o liquidación firmada.

  — [BanRep, Liquidación y pago](https://banrep.gov.co/es/servicios/liquidacion-y-pago-del-oro-vendido-banco-republica)
- Tope de BanRep para barequeros: 2.000 gramos brutos por día. — [BanRep, Requisitos](https://banrep.gov.co/es/servicios/requisitos-para-venderle-oro-banco-republica-0) (vía resumen de búsqueda)
- Regalías por ley: 4 % para oro y plata, y 6 % para oro de aluvión (Ley 366 de 1997). Esta cifra antigua difiere del 4 % que BanRep aplica hoy, así que hay que verificar el régimen vigente. — [Ley 366 de 1997](https://www.dmsjuridica.com/buscador_20179478954/legislacion/leyes/2020/11/24/ley-366-de-1997/?print=pdf)
- El mercado formal (exportadores y C.I.) paga 90–93,5 % del internacional para cubrir la exportación. — [El Colombiano, jun. 2026](https://www.elcolombiano.com/negocios/contrabando-oro-venezuela-sindicato-denuncia-colombia-FM38253897)
- Trazabilidad: el explotador inscrito en el RUCOM debe emitir un certificado de origen en cada venta. Sin certificado ni registro en el RUCOM, el mineral puede ser decomisado. — [UPME/ACM 2024, p. 56](https://acmineria.com.co/wp-content/uploads/2024/01/Estudio_sobre_las_dinamicas_oferta_demanda_Oro_2024.pdf)
- Menos del 10 % de los 1.437 comercializadores de oro inscritos en el RUCOM (2018) figuraban como exportadores. — [EConcept/BanRep 2019](https://www.banrep.gov.co/sites/default/files/publicaciones/archivos/resumen-ejecutivo-comercializacion-oro.pdf)

### Inferences
- **[CÁLCULO PROPIO] Liquidación típica de una barra:**
  `Pago = (peso_barra × ley_ensayo × %pagable) × P_fino_COP/g × (1 − d_CI) − tarifas − retenciones`
  - Con `d_CI` ≈ 6,5–10 %, coherente con el 90–93,5 % de El Colombiano.
- **[ESTIMACIÓN]** Las C.I. y fundidoras locales suelen fijar el precio el día de la entrega o la venta y pagar en 24–72 h. No hallé contratos publicados que lo confirmen.

### Gaps
- Sin datos públicos de:
  - tolerancia de ensayo de las C.I. colombianas;
  - lotes mínimos;
  - tarifas de fundición y ensayo en Medellín (laboratorios privados);
  - % pagable local.

  Hace falta preguntar directamente a 2 o 3 C.I. o fundidoras.

## 6. Márgenes brutos, dónde se gana o pierde, capital de trabajo

### Takeaway
El margen bruto de la compraventa es la diferencia entre lo que le paga la C.I. o fundidora (~90–93,5 % del internacional) y lo que paga al cliente, menos merma, tarifas y retenciones. Se pierde por:
- sobreestimar la ley;
- la merma;
- la caída del precio mientras el oro está en inventario.

El negocio opera con mucho efectivo porque mineros y barequeros cobran de contado y la banca restringe las cuentas del sector.

### Cited Findings
- La cadena de descuentos (10 % → 15 % → 20 % frente a la C.I.) "constituye una renta considerable". Según los entrevistados, parte cubre costos de intermediación y parte va a grupos ilegales, sobre todo el diferencial entre "oro tipo A" y "oro tipo B". — [EConcept/BanRep 2019](https://www.banrep.gov.co/sites/default/files/publicaciones/archivos/resumen-ejecutivo-comercializacion-oro.pdf)
- Las comercializadoras locales pagan en efectivo a mineros y barequeros. Un comprador del Bajo Cauca dice llevar "una maleta llena de dinero". Los bancos han cerrado cuentas al sector. — [El Colombiano, "Tras el oro turbio"](https://www.elcolombiano.com/especiales/tras-el-oro-turbio/dinero-de-oro-en-los-bancos)
- Los compradores ligados a Venezuela llevan entre COP 2.000 y 10.000 millones en efectivo por bolsa a zonas mineras. Algunos exportadores formales cayeron de más de 50 kg semanales a ~10 kg por esa competencia. — [El Colombiano, jun. 2026](https://www.elcolombiano.com/negocios/contrabando-oro-venezuela-sindicato-denuncia-colombia-FM38253897)
- Demanda interna de joyería: escenario medio de ~752 kg de oro al año (estimación de 2019). — [EConcept/BanRep 2019](https://www.banrep.gov.co/sites/default/files/publicaciones/archivos/resumen-ejecutivo-comercializacion-oro.pdf)
- En España, la diferencia entre la oferta más alta y la más baja por la misma pieza llegó al 400 %, y las compraventas tendían a ofrecer los precios medios más bajos. — [OCU](https://www.ocu.org/dinero/deposito-inversion/informe/compraventa-de-oro) (no es dato colombiano)

### Inferences
- **[CÁLCULO PROPIO] Ejemplo ilustrativo** (supuestos, no datos):
  - Spot 24k: COP 409.725/g.
  - La compraventa paga el 18k al 85 % del valor fino, es decir 409.725 × 0,75 × 0,85 ≈ COP 261.200/g bruto.
  - Vende la barra a una C.I. al 92 % del fino, con 1,5 % de merma y 0,5 % de tarifas.
  - Ingreso por gramo bruto comprado: 409.725 × 0,75 × 0,985 × 0,92 × 0,995 ≈ COP 277.000.
  - Margen bruto ≈ 6 % sobre el costo, antes de retenciones, costos fijos y riesgo de precio.
- **[CÁLCULO PROPIO] Sensibilidad:**
  - Un error de ley de 0,750 a 0,730 (−2,7 %) o una caída del spot de ~3 % mientras el oro está en inventario consume casi todo ese margen.
  - Conviene vender rápido (días) o cubrir el precio.
  - El inventario medio en días define el capital de trabajo: compras diarias en efectivo × días hasta cobrar a la C.I.
- **[ESTIMACIÓN]** El ciclo típico (comprar, acumular hasta tener un lote, fundir, vender a la C.I. y cobrar en 1–3 días) suele durar de pocos días a dos semanas. No encontré fuentes que lo midan.

### Gaps
- No hay datos publicados de márgenes reales de compraventas colombianas ni de días de inventario típicos.
- Tampoco encontré la carga tributaria efectiva sobre la compraventa de joyería usada (como IVA en oro no monetario o retenciones de la C.I. a la compraventa); en ese caso solo tengo las retenciones de BanRep.
- Las fuentes con cifras de la cadena (EConcept 2019, El Colombiano 2020) son antiguas. La de 2026 (90–93,5 %) proviene de un sindicato o gremio citado en prensa.
