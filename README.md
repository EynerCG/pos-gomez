# POS Gómez

Sistema para una **compraventa de oro** en Colombia: compra de oro en efectivo, fundición y venta de lotes a la fundidora. Tiene una nube y una caja que funciona sin internet y sincroniza con la nube.

| Parte | Tecnología | Carpeta |
|---|---|---|
| API nube | Java 21, Spring Boot 4.1, PostgreSQL (Supabase) | `backend/server` |
| Servidor de caja | La misma app con perfil local y SQLite | `backend/local` |
| Reglas del negocio | Java puro (hexagonal) | `backend/domain`, `backend/application` |
| Adaptadores | JPA (`persistence`) y REST común (`api`) | `backend/persistence`, `backend/api` |
| Web y escritorio | React, TypeScript, Vite | `frontend` |
| Decisiones | ADRs | `docs/decisiones` |

El código, la base de datos y la API están en **inglés** (ADR-010). Los documentos y los mensajes para el usuario están en español. El [glosario](docs/glosario.md) traduce los términos del negocio.

## Requisitos

- JDK 21 o superior (`JAVA_HOME`); JDK 26 para el arranque rápido.
- Maven 3.9.
- Node 24.
- Docker Desktop.

## Desarrollo

```powershell
docker compose up -d                       # PostgreSQL en 127.0.0.1:15432
cd backend; mvn verify                     # compila y corre pruebas y controles de calidad
$env:POS_OWNER_USERNAME="dueno"; $env:POS_OWNER_PASSWORD="una-clave-larga"
java -jar server/target/server-0.1.0-SNAPSHOT.jar      # API nube en :8080
java -jar local/target/local-0.1.0-SNAPSHOT.jar        # caja en :17801 (datos en ~/.pos-gomez/pos.db)
```

### Frontend (Gómez Oro)

Pantallas en React con la identidad «esmeralda y oro»: comprar oro (varias compras en pestañas, peso en gramos, castellanos o tomines, F2 agrega línea y Ctrl+Enter paga), turno y caja, bóveda, fundición (armar lote desde la bóveda, pesar el grano, ensayo, venta a la fundidora o C.I., anulación y trazabilidad hasta cada compra y vendedor), tablero (periodo comparado con el anterior, margen frente al mercado, compras por día y por ley, vendedores nuevos y recurrentes, horas de más compras, fundición, oro quieto en bóveda, caja y alertas), tarifas (el dueño consulta el mercado y aplica las tarifas) y reportes con Excel, y sedes (solo el dueño). La cinta de arriba muestra el oro fino por gramo, tomín, castellano, onza troy o libra (500 g). Se adapta a celular con menú desplegable, tiene tema claro y oscuro, y el comprobante se imprime en papel de 80 mm.

```powershell
cd frontend; npm install
npm run dev                                 # http://localhost:5173 contra la API de Render
$env:POS_API_TARGET="http://localhost:8080"; npm run dev   # contra la API local
```

En desarrollo, Vite reenvía `/api` a `POS_API_TARGET`, así que no hace falta configurar CORS. Para un build servido desde otro dominio se pone `VITE_API_URL` (ver `frontend/.env.example`). Los tipos de la API salen de OpenAPI con la API local arrancada: `npx openapi-typescript http://localhost:8080/v3/api-docs -o src/api/schema.d.ts`.

## Variables de entorno

| Variable | Dónde | Para qué |
|---|---|---|
| `POS_DB_URL`, `POS_DB_USER`, `POS_DB_PASSWORD` | nube | PostgreSQL. En Supabase: `jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres?sslmode=require`. |
| `POS_CORS_ORIGINS` | nube | Orígenes web permitidos, por ejemplo `https://app.tudominio.com,http://tauri.localhost`. |
| `POS_OWNER_USERNAME`, `POS_OWNER_PASSWORD` | nube | Crean el primer dueño si no hay usuarios. Quítalas después. |
| `POS_JWT_SECRET` | nube y caja | Firma de los tokens (mínimo 32 caracteres). |
| `POS_SWAGGER` | nube y caja | `false` en producción. |
| `POS_STATION_ID`, `POS_STATION_SECRET` | caja | Identidad de la caja. Se obtienen al registrarla con `POST /api/stations`. |
| `POS_CLOUD_URL`, `POS_DATA` | caja | URL de la nube y carpeta de datos. Los registros quedan en `POS_DATA/logs/pos-local.log` (10 MB por archivo, 14 archivos). |
| `POS_STATION_STALE_HOURS` | nube | Horas sin sincronizar para que una caja aparezca como atrasada en el monitoreo (24 por defecto). |
| `POS_MARKET_ENABLED`, `POS_MARKET_CRON` | nube | Consulta automática del precio del oro y la TRM (activa por defecto, cada hora de 8 a 18, de lunes a sábado). |
| `POS_GOLDAPI_KEY` | nube | Opcional: clave gratuita de GoldAPI.io para tener una segunda fuente del precio del oro y compararlas. |

## API

La documentación interactiva está en `/swagger-ui.html`: nube en http://localhost:8080/swagger-ui.html, caja en http://127.0.0.1:17801/swagger-ui.html. Toda la API exige iniciar sesión (`POST /api/auth/login`), salvo la salud del servicio y Swagger.

- **Sesión:** `POST /api/auth/login`, `/refresh`, `/logout`, `/password`; `GET /api/auth/me`.
- **Organización** (solo nube): `/api/branches` (crear y editar), `/api/users` (con `POST /api/users/{id}/password` para restablecer la contraseña), `/api/stations` (registrar y revocar cajas), `/api/audit`.
- **Oro, consultas** (nube y caja):
  - `GET /api/gold/karats`
  - `GET /api/gold/rates`
  - `GET /api/gold/rates/{karatId}/history`
  - `GET /api/gold/simulate?karatId=…&grams=…`
  - `GET /api/settings`
- **Oro, cambios** (solo el dueño, solo en la nube):
  - `POST /api/gold/quotes` (USD/oz + TRM, o gramo fino)
  - `POST /api/gold/rates/preview`
  - `POST /api/gold/rates/auto-calculate`
  - `PUT /api/gold/rates/{karatId}`
  - `POST|PUT /api/gold/karats`
  - `PUT /api/settings`
- **Compra, caja y bóveda** (nube y caja; en la nube el dueño indica `branchId`):
  - `GET /api/sellers?documentType=CC&documentNumber=…`
  - `POST /api/purchases` (con `idempotencyKey`), `GET /api/purchases`, `GET /api/purchases/{id}`
  - `GET /api/purchases/{id}/receipt`, `POST /api/purchases/{id}/void` (solo el dueño)
  - `POST /api/shifts/open`, `GET /api/shifts/current`, `POST /api/shifts/current/movements`, `POST /api/shifts/current/close`
  - `GET /api/vault`
  - `GET /api/shifts` (historial con arqueo), `GET /api/shifts/{id}`
  - `GET /api/sellers/search?q=…`, `PUT /api/sellers/{id}` (corregir nombre o celular)
  - Numeración (solo el dueño): `GET /api/receipt-numbers`, `PUT /api/receipt-numbers/next` (continuar desde talonarios de papel), `POST /api/receipt-numbers/repair`
  - Cada línea de compra lleva `goldType`: `LOOSE` (oro suelto, por defecto) o `SMELTED` (oro fundido).
- **Fundición y venta a la fundidora** (nube y caja):
  - `GET /api/smelting/available`: piezas en bóveda
  - `POST /api/smelting/lots`, `GET /api/smelting/lots`, `GET /api/smelting/lots/{id}`
  - `POST /api/smelting/lots/{id}/smelt` (granalla y merma), `/assay` (ley ensayada), `/sell` (liquidación y ganancia), `/cancel` (deshacer antes de fundir)
- **Dashboard:** `GET /api/dashboard?branchId=…&day=AAAA-MM-DD` (compras del día, bóveda, efectivo en turnos y último lote).
- **Analítica del tablero:** `GET /api/dashboard/analytics?from=AAAA-MM-DD&to=AAAA-MM-DD&branchId=…` (hasta 366 días; indicadores del rango y del rango anterior de igual duración, margen valorando el oro fino al precio de referencia vigente en cada compra, serie diaria, mezcla por ley, tipo y sede, mapa día×hora, mejores vendedores, fundición, antigüedad de la bóveda y caja).
- **Unidades de peso** (gramo, castellano, tomín, real, grano y onza troy):
  - Todo se guarda en gramos (miligramos en la base). Las demás unidades sirven para pesar y para mostrar.
  - Equivalencias por defecto del Banco de la República: castellano 4,6 g, tomín 0,575 g, real 0,287 g; el grano, 1/12 de tomín: 0,048 g. El dueño las cambia en `PUT /api/settings` (`weights`). La onza troy es fija: 31,1034768 g.
  - En la compra, cada línea acepta `weightUnit` con `grossWeight` y `deductionWeight` en esa unidad (`grossGrams` y `deductionGrams` siguen sirviendo). La línea recuerda la unidad y su equivalencia de ese día (`weightUnit`, `grossInUnit`, `unitGrams`).
  - `GET /api/gold/rates` trae también `pricePerCastellano` y `pricePerTomin`. `GET /api/gold/simulate` acepta `unit`. `GET /api/gold/weights?quantity=11&unit=TOMIN` convierte a todas las unidades y da "1 castellano 3 tomines".
  - El comprobante trae `netWeights` con el peso neto en castellanos y tomines, y el Excel muestra la unidad de pesaje.
- **Reportes por rango de fechas** (hora de Colombia, hasta 366 días):
  - `GET /api/reports/summary?from=AAAA-MM-DD&to=AAAA-MM-DD&branchId=…`: JSON con las compras línea por línea, el resumen por ley y tipo de oro, los totales, los turnos y los lotes.
  - `GET /api/reports/export.xlsx?…`: el mismo reporte en Excel, con las hojas Compras, Resumen por ley, Turnos y Lotes. Los números quedan como números para poder sumarlos.
  - El dueño ve todas las sedes o una; el administrador, solo la suya. En la caja funciona sin conexión con los datos locales.
- **Precio internacional del oro y TRM automáticos** (solo nube, dueño):
  - La nube consulta gold-api.com (y GoldAPI.io si hay clave) y la TRM oficial de datos.gov.co, y registra la cotización de referencia a nombre del sistema. Las cajas la reciben al sincronizar.
  - Nada se registra si no responde ninguna fuente, si falta la TRM, si dos fuentes difieren más del 2 % o si el precio salta más del 15 % frente a la última cotización automática. En ese caso la respuesta dice por qué y la cotización manual sigue funcionando.
  - Las tarifas de compra no cambian solas: el dueño revisa y aplica (`preview` y `auto-calculate`), como con una cotización manual.
  - `POST /api/gold/market/refresh` (consultar ahora) y `GET /api/gold/market` (último intento, con lo que respondió cada fuente).
- **Vendedores duplicados** (solo el dueño): `POST /api/sellers/{id}/merge` con `{"duplicateId": …}` pasa las compras del duplicado al vendedor que queda, con auditoría. El duplicado deja de salir en las búsquedas (`mergedInto`), y las compras que lleguen después desde una caja con el duplicado se pasan solas.
- **Numeración anual** (opcional): con `yearlyNumbering` en `PUT /api/settings` los comprobantes llevan el año y reinician cada enero (`C1-2027-000001`). Sin ella siguen continuos (`C1-000123`).
- **Paginación:** las listas largas (compras, vendedores, turnos, lotes, historial de tarifas, auditoría) aceptan `page` (desde 0) y `limit`. Si una página trae menos de `limit` elementos, es la última.
- **Seguridad y monitoreo:**
  - Inicio de sesión: después de 20 intentos fallidos desde la misma IP en 15 minutos, responde 429 con `Retry-After` durante 15 minutos.
  - Caja: el secreto se guarda cifrado con la protección de datos de Windows (DPAPI) en `station-credentials.dat`. Las variables `POS_STATION_ID` y `POS_STATION_SECRET` solo hacen falta la primera vez. `GET|PUT /api/station/credentials` (administrar sistema) para verlo o cambiarlo.
  - Cada respuesta trae `X-Request-Id`, que también aparece en los registros. Un error inesperado responde 500 con `requestId` para buscarlo.
  - `GET /api/monitoring` (solo nube): errores de las últimas 24 horas, el último error, cajas sin sincronizar y tarifas vencidas, con `attention: true` si algo necesita revisión.
- **Sincronización de la caja:** `GET /api/sync/organization`, `GET /api/sync/rates`, `POST /api/sync/upload` (cola de salida; responde aceptados y rechazados) y `GET /api/sync/changes?after=…` (cambios de la sede), con las cabeceras `X-Station-Id` y `X-Station-Secret`. En la caja, `GET /api/sync/status` muestra los cambios pendientes de subir y los rechazados por la nube.

Todo precio trae `exact`, `rounded` y `difference`. El redondeo (`NONE`, `DOWN` o `UP`, a un múltiplo) se configura por separado para la tarifa y para el total.

## Despliegue

Nube en Render (Docker, `render.yaml`) y base en Supabase: pasos en [docs/despliegue.md](docs/despliegue.md).

## Arranque rápido de la caja (ADR-007)

```powershell
mvn -f backend/pom.xml package -DskipTests
.\backend\scripts\prepare-fast-start.ps1 -App local
```

Extrae el jar y genera la caché AOT de Java 26. La caja pasa de ~17,7 s a ~6,5 s.

## Calidad (ADR-009)

`mvn -f backend/pom.xml verify` corre todos los controles:
- las pruebas,
- la cobertura mínima (JaCoCo),
- las reglas de arquitectura (ArchUnit),
- el análisis estático (SpotBugs),
- el formato (Spotless).

Si el formato falla: `mvn -f backend/pom.xml spotless:apply`.

El informe de cobertura total queda en `backend/server/target/site/jacoco-aggregate/index.html`.

### SonarQube Cloud

En GitHub, después de `mvn verify`, el CI manda el análisis y la cobertura a SonarQube Cloud: organización `eynercg`, proyecto `EynerCG_pos-gomez`, plan gratis (hasta 50.000 líneas privadas; el backend tiene unas 7.500). Solo corre si existe el secreto `SONAR_TOKEN`; sin él, el paso se salta y el CI sigue igual.

Para activarlo, una sola vez:
1. Entra a https://sonarcloud.io con GitHub e importa tu cuenta `EynerCG` como organización, en el plan **Free**. Si la clave de la organización no queda como `eynercg`, cámbiala en `backend/pom.xml` (`sonar.organization`).
2. **Analyze new project** → `pos-gomez`. Como método de análisis elige **GitHub Actions** y desactiva **Automatic Analysis** (Administration → Analysis Method), porque las dos formas no pueden ir juntas.
3. Copia el token que te da SonarQube Cloud y guárdalo en GitHub: repositorio → Settings → Secrets and variables → Actions → **New repository secret**, con el nombre `SONAR_TOKEN`.
4. Haz un push o vuelve a correr el CI. El resultado queda en https://sonarcloud.io/project/overview?id=EynerCG_pos-gomez.
