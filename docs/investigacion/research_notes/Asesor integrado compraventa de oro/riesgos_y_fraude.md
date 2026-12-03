# Riesgos, fraudes y fuentes de pérdida en una compraventa de oro (Colombia) y qué puede detectar el POS

> Notas de investigación (diciembre 2026). Toda afirmación con fuente lleva su URL. Lo que no pude respaldar está en "Gaps" o marcado como inferencia. Muchas fuentes de técnicas de detección son de fabricantes de equipos (Evident/Olympus, Thermo Fisher) o de vendedores de joyería/bullion: tómense con cautela.

## 1. Fraude de producto: enchapado, relleno, núcleos de tungsteno/plomo, marcas falsas, oro de mina adulterado

### Takeaway
Ninguna prueba sola basta: el ácido y el imán engañan con piezas enchapadas, el XRF solo lee la superficie y el tungsteno tiene casi la misma densidad que el oro. Lo práctico en mostrador es combinar marca + ácido/piedra de toque + densidad + XRF y, si hay duda, cortar o limar la pieza. Un POS no detecta el metal, pero sí puede obligar a registrar qué pruebas se hicieron y señalar las incoherencias (peso/volumen, marca vs. kilataje medido).

### Cited Findings
- Las marcas GP, GF, GEP, HGE, RGP indican enchapado o relleno (oro superficial sobre metal base). Un sello 14K/585 es buena señal, pero los sellos se falsifican con facilidad — [resumen de guías de consumo: Gem Society](https://www.gemsociety.org/article/calculating-karat-content-gold-interpreting-marks/); [SD Bullion](https://sdbullion.com/blog/how-to-tell-if-gold-is-real)
- Fuera de Norteamérica "gold filled" se usa a veces como sinónimo de enchapado, así que la terminología es poco fiable — [Stones and Findings](https://stonesandfindings.com/how-to-to-tell-real-vs-fake-gold-filled-plated-vs-genuine-gold-filled-gold-acid-test/)
- Barras y cospeles de tungsteno enchapados o envueltos en oro real pasan la prueba de densidad, la del imán y el ácido superficial — [SD Bullion](https://sdbullion.com/blog/how-to-tell-if-gold-is-real)
- Prueba de piedra de toque + ácido nítrico: si la raya cambia de color o se disuelve, es metal base; también se usa agua regia. Las piezas enchapadas pueden engañar al ácido — [Gem Society](https://www.gemsociety.org/article/calculating-karat-content-gold-interpreting-marks/)
- Thermo Fisher documenta collares de cuentas enchapadas que engañaron a dueños de compraventas en las pruebas de imán y de ácido; un analizador XRF las habría detectado — [Thermo Fisher](https://thermofisher.com/blog/metals/fake-gold-bead-necklaces-fooling-shop-owners)
- Densidad: un estudio malasio con pesaje hidrostático midió el oro en 19,268 g/ml y el tungsteno en 19,206 g/ml. Para detectar la mezcla con tungsteno se requiere una precisión de al menos 0,01 g/ml, y los instrumentos estándar tenían una incertidumbre de ~0,2 g/ml — [Journal UMK](https://journal.umk.edu.my/index.php/teniat/article/download/745/524/4665)
- Se reportó en el Reino Unido una barra de 1.000 g con núcleo de tungsteno que en un XRF portátil midió 99,998 % Au en superficie — [Mining.com](https://www.mining.com/gold-bar-with-tungsten-core-found-in-uk/) (página no accesible directamente: 403; dato tomado del resumen del buscador)
- Ultrasonido: el sonido viaja más rápido en el tungsteno, así que una barra de tungsteno enchapada "mide" menos espesor que el real (p. ej. 5,0 mm). Se recomienda combinar XRF + densidad + ultrasonido — [Evident Scientific (fabricante)](https://ims.evidentscientific.com/en/applications/ut-testing-gold-bars); [Evident, guía de pruebas de oro](https://ims.evidentscientific.com/en/insights/gold-testing-webinar)
- Oro de mina: el Banco de la República acepta oro obtenido con mercurio (amalgamado), cianuro, ácidos o soda cáustica, siempre que esté libre de impurezas como arenillas, jagua, cuarzo y piritas, que el vendedor debe retirar antes de entregarlo — [Banco de la República, requisitos para vender oro](https://www.banrep.gov.co/en/node/56696) (dato del resumen del buscador; la página respondió con un desafío anti-bot y no se leyó completa)
- El oro doré bruto (de mina) suele tener entre ~90 % y 98 % de oro, mezclado con plata, cobre y hierro — [StoneX Bullion](https://stonexbullion.com/es/blog/fundicion-del-oro/)
- En Colombia, restos de mercurio sin quemar se vierten a los ríos en zonas mineras, y la minería artesanal emite más de 100 t de mercurio al año (contexto: el oro de mina mal "quemado" puede traer mercurio residual) — [Portafolio](https://www.portafolio.co/internacional/explotacion-de-oro-aumenta-de-precio-y-se-sustituye-por-mercurio-591673); [Sinopsis Nacional ASGM, MinAmbiente](https://www.minambiente.gov.co/wp-content/uploads/2021/06/Sinopsis_Nacional_de_la_ASGM.pdf)
- Caso de referencia (Paraguay, 2024): extranjeros mostraron joyas de 18 k auténticas, el joyero las verificó, pagó 100 millones de guaraníes en efectivo y le entregaron réplicas (cambiazo después de la verificación) — [Prensa Mercosur](https://prensamercosur.org/2024/08/09/buscan-a-colombianos-tras-huir-con-millonario-botin-tras-estafar-a-joyero-caaguaceno/)
- Caso Global Handing (Medellín): el dueño intentó hacer pasar barras de plata por oro en una videollamada para obtener 9.000 millones de pesos de un comprador panameño; el engaño se descubrió — [Infobae, ago. 2025](https://www.infobae.com/colombia/2025/08/02/mas-de-20-inversionistas-antioquenos-fueron-estafados-en-negocio-de-compra-y-venta-de-oro/)

### Inferences
- Tabla de detección práctica (síntesis de las fuentes anteriores):
  - Enchapado/relleno (GP/GF): sello, desgaste en bordes, limado profundo + ácido, XRF (enchapado delgado).
  - Núcleo de tungsteno: densidad no basta; XRF tampoco si el enchapado es grueso; usar ultrasonido, perforar o cortar. En joyería pequeña el riesgo es menor que en barras.
  - Núcleo de plomo o relleno en piezas huecas: la densidad sí lo delata (el plomo ~11,3 g/cm³ es muy inferior al oro); peso anómalamente alto o bajo para el tamaño; cortar.
  - Sello falso (750 en pieza de 14 k): el ácido de 18 k o el XRF muestran una ley menor.
  - Soldadura de baja ley: XRF puntual en uniones; la fundición del lote lo revela al ensayar.
  - Oro de mina con arenas, mercurio u otros metales: retirar impurezas, "requemar"/fundir una muestra antes de pagar, ensayar la ley.
- Reglas del POS (con datos que ya registra):
  - Campo obligatorio "método de verificación" por línea (ácido, XRF, densidad, corte); bloquear el pago por encima de un umbral de gramos o de COP si solo hay prueba de ácido.
  - Si se capturan volumen o densidad: alerta cuando la densidad calculada se desvía del rango esperado para el kilataje declarado.
  - Alerta "kilataje declarado ≠ kilataje medido" (sello 750 pero XRF 58 %): señal de pieza fraudulenta y de vendedor a revisar.
  - Lote de oro de mina: exigir el peso antes y después de quemar/fundir la muestra y registrar la merma.
  - Para prevenir el cambiazo, el flujo del POS debe tomar la foto y el peso de la pieza justo antes del pago, no solo al inicio.

### Gaps
- No encontré estadísticas colombianas consolidadas (Policía/Fiscalía) sobre compraventas engañadas con oro falso, ni la frecuencia de cada técnica.
- No encontré fuentes primarias colombianas sobre "oro golfi", "oro italiano" o sellos falsos en el mercado local.
- No hay cifras confiables de cuánto peso pierde el oro amalgamado al requemarlo en la compra.

## 2. Errores de pesaje y medida (calibración, humedad, redondeo, castellanos/tomines, descuento de piedras)

### Takeaway
En Colombia conviven el gramo y las unidades mineras tradicionales. El Banco de la República usa castellano = 4,6 g, tomín = 0,575 g y real = 0,287 g, mientras que las equivalencias coloniales dan valores algo distintos, lo que es una fuente de errores o de ventaja en la negociación. El POS debe trabajar internamente en gramos con equivalencias fijas y auditables.

### Cited Findings
- El Banco de la República publica sus precios de compra también por castellano (4,6 g), tomín (0,575 g) y real (0,287 g) — [Banco de la República (PDF)](https://banrep.gov.co/es/print/pdf/node/56726); [BanRep EN](https://www.banrep.gov.co/en/node/56726)
- Equivalencia colonial: 1 castellano = 8 tomines = 96 granos; otro diccionario da ~596 mg por tomín (8 tomines ≈ 4,77 g frente a los 4,6 g del BanRep) — [BanRep, cuadros coloniales](https://www.banrep.gov.co/sites/default/files/paginas/lbr_colonial_cuadros4.pdf); [ProZ glosario](https://ita.proz.com/kudoz/spanish-to-english/archaeology/2737900-tom%C3%ADn.html)
- Entre las impurezas que el oro de mina debe tener retiradas antes de la venta están arenillas, jagua, cuarzo y piritas (peso que no es oro) — [Banco de la República](https://www.banrep.gov.co/en/node/56696)

### Inferences
- Riesgos y reglas:
  - Unidad: el POS debe fijar la equivalencia (configurable, por defecto la del BanRep) y mostrar siempre los gramos; alertar si el operador digita en castellanos un valor no múltiplo razonable o si la conversión difiere de la configurada.
  - Calibración: registrar la verificación diaria con una pesa patrón al abrir el turno; bloquear compras si no se registró.
  - Captura directa desde la balanza (RS-232/USB) en vez de digitación manual; alerta si el peso se escribió a mano.
  - Redondeo: registrar el peso con la resolución de la balanza (p. ej. 0,01 g) y no redondear a favor de ninguna parte; vigilar compras con pesos "redondos" (x,00 g) repetidos por el mismo cajero.
  - Piedras: obligar a registrar el peso bruto, el descuento por piedras y el peso neto; alerta si el descuento es 0 en piezas marcadas "con piedra" o si es atípico.
  - Humedad/oro de mina: registrar el peso húmedo/sucio y el seco/limpio.

### Gaps
- No encontré normas de metrología legal (SIC) ni datos de incidencia de balanzas descalibradas en compraventas colombianas.

## 3. Riesgo de precio (tarifa desactualizada, volatilidad del oro y del COP/USD, tiempo en inventario)

### Takeaway
2025 fue un año de récords: el oro pasó de ~US$3.500/oz en abril a más de US$4.100 en octubre y a ~US$4.497 en diciembre, mientras el peso colombiano tuvo presiones. Con movimientos así, comprar con una tarifa de horas atrás o retener inventario días antes de fundir o vender expone directamente el margen. Un POS puede impedir comprar con una tarifa vencida y medir la exposición del inventario abierto.

### Cited Findings
- En abril de 2025 el oro llegó a ~US$3.500/oz tras los anuncios de aranceles; el 14 de octubre superó los US$4.100 (mejor año desde 1979); a finales de octubre pasó los US$4.300 — [El Colombiano](https://www.elcolombiano.com/negocios/precio-oro-plata-record-historico-LL28899983); [El Colombiano](https://www.elcolombiano.com/negocios/precio-oro-rompe-record-4-300-dolares-por-onza-exportacion-colombia-JE30071697)
- A finales de diciembre de 2025 el oro al contado marcó un máximo cercano a US$4.497 — [La República](https://www.larepublica.co/finanzas/el-oro-supero-us-4-400-y-se-encamina-a-mayor-pico-por-recorte-de-tasas-4295198)
- En octubre de 2025 el peso se depreció por la salida de capitales y la incertidumbre fiscal — [El Colombiano](https://www.elcolombiano.com/negocios/precio-historico-del-oro-porque-esta-subiendo-FK29767310)
- El mercado del oro en Colombia es libre desde la Ley 9 de 1991; el Banco de la República publica precios diarios de compra y venta en pesos — [Banco de la República](https://www.banrep.gov.co/es/banco/otros-servicios/compra-venta-metales-preciosos?page=1)
- El caso Global Handing muestra el riesgo de liquidez: usar anticipos de exportaciones para cubrir deudas creó un "déficit estructural"; los inversionistas reclaman ~45.000 millones de pesos — [Infobae](https://www.infobae.com/colombia/2025/08/02/mas-de-20-inversionistas-antioquenos-fueron-estafados-en-negocio-de-compra-y-venta-de-oro/); [El Colombiano](https://www.elcolombiano.com/medellin/empresarios-estafados-por-oro-medellin-AI28200624)

### Inferences
- Reglas del POS:
  - Cada tarifa lleva la marca de tiempo y la fuente; bloquear o pedir autorización si la tarifa tiene más de N minutos o si el spot o el TRM se movieron más de X % desde que se fijó.
  - Exposición: gramos finos en inventario no vendido ni fundido × precio actual vs. costo; antigüedad promedio del inventario; alerta cuando la exposición supera un límite.
  - Margen por línea: (precio de referencia del día × ley × peso) − pagado; alerta si el margen cae por debajo del mínimo (protege también contra el robo interno, ver §5).
- En subidas fuertes, el riesgo principal es pagar con una tarifa vieja alta en bajadas; en subidas, el vendedor presiona para que se use el precio del momento.

### Gaps
- No encontré datos de la volatilidad diaria del oro en COP calculada formalmente para 2025–2026, ni del tiempo típico de inventario de una compraventa colombiana.

## 4. Riesgo de fundición y ensayo (merma del crisol, ley menor a la declarada, disputas con el refinador)

### Takeaway
Al fundir se pierde metal en la escoria y la ley real tras el ensayo puede ser inferior a la estimada en mostrador (soldaduras, enchapados no detectados, impurezas del oro de mina). No encontré cifras publicadas y confiables del porcentaje de merma típico; por eso el POS debería medirlo con los propios datos del negocio (peso comprado vs. peso fundido vs. ley ensayada por lote).

### Cited Findings
- En la fundición, las impurezas y los fundentes forman escoria que flota sobre el metal en el crisol; es una fuente de pérdida del metal — [StoneX Bullion](https://stonexbullion.com/es/blog/fundicion-del-oro/)
- En el ensayo al fuego, el azufre de minerales refractarios forma sulfuros con el plomo, impide separar bien la fase metálica y produce pérdidas de oro y resultados erróneos (fuente de disputas de ensayo en oro de mina) — [Repositorio U. de Ica](https://repositorio.unica.edu.pe/bitstreams/ba694801-f4b5-4a9e-999c-8d020cc4537b/download)
- Control de referencia en una joyería: lo comprado se pesa y se separa en bolsas por metal y ley antes de un periodo de retención y del envío al refinador — [JCK](https://jckonline.com/?p=37161)

### Inferences
- Reglas del POS:
  - Lote = conjunto de líneas de compra (con ley estimada) → peso enviado a fundir → peso del lingote → ley ensayada. Calcular: merma física %, desviación de ley (estimada vs. ensayada) y oro fino esperado vs. obtenido.
  - Alerta si la merma del lote supera el promedio histórico + k·σ, o si la desviación de ley se concentra en un cajero, un vendedor o un tipo de pieza (identifica fallas en la prueba o fraudes).
  - Conservar una muestra o contramuestra y el certificado del refinador por lote para disputas.

### Gaps
- No encontré cifras publicadas y confiables de merma típica de fundición de chatarra de joyería (porcentaje) ni de tolerancias contractuales entre compraventas y refinadores colombianos.

## 5. Riesgo de efectivo y de empleados (atracos, faltantes, robo interno, compras ficticias)

### Takeaway
El negocio maneja mucho efectivo y oro, por lo que atrae atracos violentos (Medellín ha tenido golpes de 12 kg y de más de 500 millones de pesos) y estafas con billetes falsos. Internamente, la literatura de prevención de pérdidas en joyería indica que el robo interno es una fracción grande de las pérdidas y que los empleados antiguos causan las mayores. Los registros ordenados son el principal control.

### Cited Findings
- Medellín (El Poblado): unos 15 atracadores que se hicieron pasar por agentes de la Sijín robaron ~12 kg de oro avaluados en ~2.000 millones de pesos; el robo duró 25 minutos — [Noticias Caracol](https://www.noticiascaracol.com/colombia/robo-de-oro-en-edificio-de-medellin-duro-25-minutos) (fecha exacta del hecho no confirmada)
- Bodega de oro en la avenida Las Vegas (nov. 2021): al menos 20 hombres armados (según El Heraldo, 46 en 23 motos) se llevaron elementos por más de 500 millones de pesos — [Portafolio](https://www.portafolio.co/tendencias/lo-que-se-sabe-del-comando-que-quiso-asaltar-bodega-de-oro-en-medellin-558157); [El Heraldo](https://www.elheraldo.co/colombia/2021/11/06/robo-en-medellin-ladrones-de-bodega-de-oro-eran-46-y-se-transportaban-en-23-motos-863251/)
- Medellín 2026: un joyero que fue a vender oro y esmeraldas recibió billetes falsos como pago — [Publimetro](https://www.publimetro.co/medellin/2026/03/06/asi-fue-como-joyero-termino-secuestrado-al-llegar-a-medellin-a-cumplir-cita-para-vender-oro-y-esmeraldas/)
- Bogotá (Bosa): capturaron a "los Joyeros" mientras hurtaban una compraventa — [Alcaldía de Bogotá](https://bogota.gov.co/mi-ciudad/seguridad/cayeron-los-joyeros-mientras-hurtaban-una-compraventa-al-sur-de-bogota)
- Bogotá (nov. 2026): un hombre que se hizo pasar por cliente robó ~30 millones de pesos en joyas — [Alcaldía de Bogotá](https://bogota.gov.co/mi-ciudad/seguridad/2026-11/capturado-en-bogota-un-hombre-de-60-anos-por-el-presunto-robo-de-joyas)
- Caso Global Handing: el dueño dijo que le robaron 40 kg de oro, lo que originó el déficit — [Infobae](https://www.infobae.com/colombia/2025/08/02/mas-de-20-inversionistas-antioquenos-fueron-estafados-en-negocio-de-compra-y-venta-de-oro/)
- Joyería (EE. UU.): las mayores pérdidas suelen venir de empleados antiguos; limitar las compras a personal entrenado y autorizado, documentar cada transacción, pesar y separar por metal y ley — [JCK](https://jckonline.com/?p=37161); [InStore](https://instoremag.com/when-a-longtime-employee-and-family-friend-steals-from-a-store-and-vanishes-how-should-the-owners-handle-it/)
- Encuestas de comercio minorista ubican el robo interno entre 29 % y 47 % de las mermas; la falta de controles posibilitó el 29 % de los fraudes de empleados — [SCORE](https://www.score.org/resources/10-ways-prevent-employee-theft-and-fraud); [Lightspeed](https://www.lightspeedhq.com/blog/prevent-retail-internal-theft/) (cifras generales del retail, no de compraventas de oro)
- Registros desordenados o desactualizados dificultan detectar y probar el robo — [POP Center, ASU](https://popcenter.asu.edu/sites/default/files/library/crisp/dishonesty.pdf)

### Inferences
- Esquemas internos típicos y la señal en los datos del POS:
  - Pagar más que la tarifa (con soborno o reparto con un cómplice): margen por línea bajo o negativo; "ajustes manuales de precio" concentrados en un cajero o en un vendedor.
  - Compras ficticias (registrar una compra sin oro para sacar efectivo): lote con faltante de peso al fundir; compras sin foto o sin documento; vendedor nuevo sin historial.
  - Fraccionamiento: varias compras del mismo vendedor en minutos para evadir umbrales de autorización.
  - Anulaciones/reversos: tasa de anulaciones por cajero, anulaciones después del pago, reimpresiones.
  - Compras justo antes del cierre o fuera de horario; montos redondos (p. ej. 1.000.000 exactos) que no cuadran con peso × tarifa.
  - Faltante de caja al cierre: arqueo ciego (el cajero cuenta sin ver el saldo esperado); diferencia registrada y acumulada por cajero.
- Atracos: limitar el efectivo en caja (alerta de saldo máximo y retiro a bóveda), registrar los traslados, retirar el oro del mostrador con frecuencia; verificar billetes en pagos recibidos.

### Gaps
- No hay estadísticas oficiales consolidadas de atracos a compraventas de oro en Colombia (Policía/SIEDCO) en los resultados encontrados.
- No encontré estudios específicos de robo interno en compraventas de oro colombianas.

## 6. Riesgo del vendedor (joyas robadas, volúmenes inusuales, fraccionamiento, origen del oro de mina) — solo como señales

### Takeaway
Comprar oro robado expone a receptación (art. 447 del Código Penal, 4 a 12 años de prisión). El oro de mina sin soporte de origen es un vector de lavado y de minería ilegal. El producto no implementa cumplimiento, pero el historial de vendedores del POS permite detectar las señales: un mismo vendedor que reparte joyas entre muchas tiendas, volúmenes inusuales, fraccionamiento, oro de mina sin certificado de origen.

### Cited Findings
- Receptación: quien adquiera, posea o transfiera bienes producto de un delito incurre en prisión de 4 a 12 años y multa de hasta 750 SMMLV (art. 447 C.P.) — [El Tiempo](https://www.eltiempo.com/justicia/servicios/que-es-el-delito-de-receptacion-607165); jurisprudencia sobre receptación agravada: [Corte Suprema SP2928-2024](https://archivodigitalapi.cortesuprema.gov.co/share/2024/11/Sentencias/SP2928-2024(59609).pdf)
- EE. UU.: investigadores rastrearon joyas que una sola persona vendió en 27 compraventas y tiendas "cash for gold" en cuatro años; el auge de la compra de oro desbordó los requisitos de registro pensados para las casas de empeño, y algunas jurisdicciones exigieron reportar electrónicamente a la policía los datos del vendedor y fotos de las piezas — [The Daily Record](https://thedailyrecord.com/2010/08/09/gold-thefts-prompt-police-to-monitor-sellers/)
- RUCOM: deben inscribirse los comercializadores que compran y venden minerales de forma regular y las casas de compra y venta que adquieran mineral a explotadores mineros autorizados. Están exentos quienes comercialicen productos ya elaborados para joyería. En todos los casos se debe demostrar la procedencia lícita con el certificado de origen o la declaración de producción (mineros de subsistencia) y llevar el control (consecutivo, fecha, cantidad, presentación, vendedor) — [ANM, ABC RUCOM 2025](https://www.anm.gov.co/sites/default/files/2025-07-01-abece-RUCOM-2025.pdf)
- Resolución ANM 1216 de 2025: nuevos criterios de capacidad económica para inscribirse o renovar en RUCOM — [ANM](https://anm.gov.co/sites/default/files/Resolucio%CC%81n%201216%20del%2029%20de%20abril%20de%202025%20%282025%29.pdf); [CMS](https://cms.law/en/col/publication/nueva-resolucion-de-la-anm-actualiza-los-criterios-de-capacidad-economica-para-comercializadores-de-minerales)
- Minería de subsistencia: los volúmenes máximos los fija la Resolución 40103 de 2017; la guía de MinEnergía cita como referencia un promedio de 35 g/mes y un máximo de 420 g/año. El comercializador reporta por barequero la cédula y los gramos, y la ANM los cruza con el listado — [ANM ABC RUCOM 2025](https://www.anm.gov.co/sites/default/files/2025-07-01-abece-RUCOM-2025.pdf); [Guía Minería de Subsistencia, MinEnergía](https://minenergia.gov.co/documents/16581/Gu%C3%ADa_Mineria_de_Subsistencia.pdf)
- La Resolución 363 de 2008 obliga a reportar a la UIAF a exportadores e importadores de oro, casas fundidoras y sociedades de comercialización internacional — [Supersociedades, catálogo metales](https://supersociedades.gov.co/documents/80312/6634739/CATALOGO-METALES.pdf)
- Tipologías de lavado con oro (UIAF/Asobancaria): "carrusel de oro", oro como medio de pago del narcotráfico, simulación de exportaciones, transporte clandestino por frontera — [Cartilla LAFT Oro, Asobancaria](https://www.asobancaria.com/wp-content/uploads/2016/08/CARTILLA-LAFT-ORO-V2-WEB.pdf) (el PDF dio 404 al abrirlo; índice tomado del resumen del buscador); tipologías regionales: [GAFILAT 2014–2016](https://urosario.edu.co/sites/default/files/2022-10/tipologias-regionales-gafilat-2014-2016.pdf)
- Caso de contrabando: oro vendido a las comercializadoras Gold América y Alpha Trading, que pagaban con joyas de "oro italiano" — [Semana](https://www.semana.com/nacion/articulo/asi-sacan-el-oro-de-contrabando-en-colombia/628899)
- Un lingote de 100 millones de pesos sin dueño aparente, encontrado en un bus Pereira–Medellín y destinado a una compraventa (junio 2025) — [Portafolio](https://www.portafolio.co/tendencias/sociales/la-polemica-alrededor-del-lingote-de-oro-de-100-millones-al-que-no-le-aparece-dueno-498801)
- Modalidad callejera: piden joyas prestadas para "sacar moldes" y no las devuelven (las piezas luego pueden llegar a compraventas) — [Telemedellín](https://telemedellin.tv/?p=169461)

### Inferences
- Reglas de señal sobre el historial de vendedores (sin implementar cumplimiento):
  - Frecuencia: más de N ventas o más de X gramos por vendedor en 7/30 días; vendedores que venden mucho y nunca compran.
  - Fraccionamiento: varias ventas pequeñas del mismo documento (o de documentos distintos con el mismo teléfono o dirección) el mismo día, justo por debajo de un umbral interno.
  - Patrón de joyas robadas: muchas piezas de diseño similar o de tallas distintas (anillos de distintas medidas, relojes), piezas con grabados o nombres, piezas cortadas o rotas recientemente; foto obligatoria y búsqueda de duplicados.
  - Oro de mina: volumen por barequero superior a la referencia de subsistencia (35 g/mes, 420 g/año) o sin certificado de origen / declaración de producción registrados.
  - Pago: solicitud de pago en efectivo para montos altos o a un tercero; vendedor que se niega a identificarse o que acepta cualquier precio sin negociar.
- Política: retención de las piezas antes de fundir (periodo de espera) para permitir reclamos policiales; la fuente de JCK menciona un periodo de retención como práctica.

### Gaps
- No pude leer completas las señales de alerta UIAF para el sector oro (el PDF de Asobancaria dio 404); quedan solo los títulos de las tipologías.
- No confirmé si existe una obligación vigente para compraventas (no RUCOM) de reportar a la Policía las compras de joyas usadas en Colombia ni un periodo de retención legal; no lo encontré en las fuentes revisadas.
- El límite exacto vigente de gramos por minero de subsistencia según la Resolución 40103 de 2017 no se verificó en el texto de la norma.

## 7. Qué riesgos se convierten en reglas/alertas con datos del POS

### Takeaway
Casi todos los riesgos operativos (precio, pesaje, empleado, efectivo, merma de fundición, patrón de vendedor) se detectan con datos que un POS ya registra: peso por línea, kilataje estimado y medido, tarifa con marca de tiempo, precio pagado, usuario, hora, anulaciones, arqueo y resultado del lote. El fraude de producto se detecta con instrumentos; el POS solo puede forzar el protocolo y detectar incoherencias.

### Cited Findings
- Documentar cada transacción, restringir quién compra y pesar y separar por ley son los controles base en joyería — [JCK](https://jckonline.com/?p=37161)
- El registro electrónico de los datos del vendedor y de fotos de las piezas permitió rastrear a revendedores en serie — [The Daily Record](https://thedailyrecord.com/2010/08/09/gold-thefts-prompt-police-to-monitor-sellers/)
- La ANM exige llevar, por cada compra de mineral, consecutivo, fecha, cantidad, presentación y vendedor — [ANM ABC RUCOM 2025](https://www.anm.gov.co/sites/default/files/2025-07-01-abece-RUCOM-2025.pdf)

### Inferences (catálogo de reglas propuesto)
| # | Regla | Datos | Riesgo cubierto |
|---|---|---|---|
| R1 | Tarifa vencida (> N min) o desvío del spot/TRM > X % | tarifa, timestamp, feed de precio | precio |
| R2 | Margen por línea < mínimo o precio pagado > tarifa × ley × peso | precio, peso, ley, tarifa | robo interno, error |
| R3 | Ajuste manual de precio / override; tasa por cajero | log de cambios, usuario | robo interno |
| R4 | Anulaciones, reversos y reimpresiones por cajero; anulación después del pago | log | robo interno |
| R5 | Compras en los últimos X min antes del cierre o fuera de horario | timestamp, turno | robo interno, compras ficticias |
| R6 | Montos redondos que no cuadran con peso × tarifa | total, cálculo | robo interno |
| R7 | Peso digitado a mano vs. leído de la balanza; pesos x,00 repetidos | origen del peso | pesaje, robo |
| R8 | Calibración diaria no registrada | registro de pesa patrón | pesaje |
| R9 | Descuento de piedras ausente o atípico | peso bruto/neto, tipo de pieza | pesaje, fraude |
| R10 | Kilataje sellado ≠ medido; solo prueba de ácido por encima del umbral | campo de prueba | producto |
| R11 | Densidad fuera de rango (si se mide volumen) | peso, volumen | producto (plomo, relleno) |
| R12 | Merma del lote > histórico + kσ; desviación de ley ensayada por cajero o vendedor | lote, ensayo | fundición, producto, robo |
| R13 | Arqueo ciego con diferencia; diferencias acumuladas por cajero | arqueo | efectivo |
| R14 | Saldo en caja > máximo → retiro a bóveda | caja | atraco |
| R15 | Vendedor: frecuencia/gramos en 7/30 días; fraccionamiento el mismo día | historial | joyas robadas, lavado |
| R16 | Muchas piezas similares, grabadas o rotas; fotos duplicadas | fotos, descripción | joyas robadas |
| R17 | Oro de mina sin certificado de origen o por encima de la referencia de subsistencia | documento, gramos acumulados | origen ilícito (solo señal) |
| R18 | Exposición del inventario abierto (g finos × Δprecio) y antigüedad | inventario, precio | precio |

### Gaps
- No encontré umbrales publicados (N, X, k) para estas reglas en el sector; deben calibrarse con los datos históricos del propio negocio.
