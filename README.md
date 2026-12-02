# POS Gomez

POS para joyerías en Colombia: web + app de caja que funciona sin internet y sincroniza con la nube.

| Parte | Tecnología | Carpeta |
|---|---|---|
| API nube | Java 21, Spring Boot 4.1, PostgreSQL (Supabase) | `backend/servidor` |
| Servidor de caja | La misma app con perfil local, SQLite | `backend/local` |
| Reglas del negocio | Java puro (hexagonal) | `backend/dominio`, `backend/aplicacion` |
| Web y escritorio | React, TypeScript, Vite, Tailwind, TanStack Query | `frontend` |
| Decisiones | ADRs | `docs/decisiones` |

## Requisitos

JDK 21 (`JAVA_HOME`), Maven 3.9, Node 24, Docker Desktop.

## Desarrollo

```powershell
docker compose up -d                       # PostgreSQL en 127.0.0.1:15432
cd backend; mvn verify                     # compila y corre todas las pruebas
java -jar servidor/target/servidor-0.1.0-SNAPSHOT.jar   # API nube en :8080
java -jar local/target/local-0.1.0-SNAPSHOT.jar         # caja en :17801 (datos en ~/.pos-gomez)
cd ../frontend; npm install; npm run dev                # web contra la nube en :5173
npm run dev:caja                                        # web contra la caja en :5174
```

## Probar la venta sin conexión

1. Con la nube encendida, registra una tarifa y una pieza en `http://localhost:5173`.
2. La caja baja el catálogo en ≤10 s (`http://localhost:5174`).
3. Apaga la API nube y vende desde la caja: aparece "Sin conexión · 1 venta por subir".
4. Enciende la nube: la venta sube sola y la pieza queda `VENDIDA` en la nube.

## Variables de entorno (nube)

| Variable | Ejemplo |
|---|---|
| `POS_DB_URL` | `jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres?sslmode=require` |
| `POS_DB_USER` / `POS_DB_PASSWORD` | credenciales de Supabase |
| `POS_CORS_ORIGENES` | `https://app.tudominio.com,http://tauri.localhost` |

## Pendiente (fase 0)

- Tauri + Spring local compilado con GraalVM (sidecar).
- Seguridad: usuarios, roles, JWT y dispositivos.
- Sincronización por cursor y por sede.

## Documentación de la API

Con la nube o la caja arriba, abre `/swagger-ui.html` (nube: http://localhost:8080/swagger-ui.html, caja: http://127.0.0.1:17801/swagger-ui.html). En producción se apaga con `POS_SWAGGER=false`.

## Arranque rápido de la caja (ADR-007)

```powershell
mvn -f backend/pom.xml package -DskipTests
.\backend\scripts\preparar-arranque-rapido.ps1 -App local
```

Extrae el jar y genera la caché AOT de Java 26: la caja pasa de ~17,7 s a ~6,5 s.

## Usuarios y cajas (hito 1, ADR-008)

Toda la API exige iniciar sesión (`POST /api/auth/ingresar`), salvo salud y Swagger.

| Variable | Dónde | Para qué |
|---|---|---|
| `POS_DUENO_USUARIO`, `POS_DUENO_CONTRASENA` | nube | Crea el primer dueño si no hay usuarios. Quítala después. |
| `POS_JWT_SECRETO` | nube y caja | Firma de los tokens (mínimo 32 caracteres). |
| `POS_CAJA_ID`, `POS_CAJA_SECRETO` | caja | Identidad de la caja; se obtienen al registrarla con `POST /api/cajas`. |

La caja deja entrar sin conexión con los usuarios que bajó de la nube en la última sincronización.

## Tarifas del oro (hito 2)

- Consultas (nube y caja): `GET /api/oro/leyes`, `GET /api/oro/tarifas`, `GET /api/oro/tarifas/{leyId}/historial`, `GET /api/oro/cotizar?leyId=…&gramos=…`, `GET /api/configuracion`.
- Solo el dueño, solo en la nube: `POST /api/oro/cotizaciones` (USD/oz + TRM, o gramo fino), `POST /api/oro/tarifas/previsualizar`, `POST /api/oro/tarifas/autocalcular`, `PUT /api/oro/tarifas/{leyId}`, `POST|PUT /api/oro/leyes`, `PUT /api/configuracion`.
- Todo precio trae `exacto`, `redondeado` y `diferencia`. El redondeo (ninguno, hacia abajo o hacia arriba, a un múltiplo) se configura por separado para la tarifa y para el total.

## Calidad (ADR-009)

`mvn -f backend/pom.xml verify` corre las pruebas, la cobertura mínima (JaCoCo), las reglas de arquitectura (ArchUnit), el análisis estático (SpotBugs) y el formato (Spotless). Si el formato falla: `mvn -f backend/pom.xml spotless:apply`. Informe de cobertura total: `backend/servidor/target/site/jacoco-aggregate/index.html`.
