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
