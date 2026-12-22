# Despliegue de la nube: Render + Supabase

La nube es una imagen Docker (`backend/server/Dockerfile`) que Render construye desde GitHub con el blueprint `render.yaml`. La base de datos es PostgreSQL en Supabase (ADR-005). Las tablas se crean solas con Flyway al primer arranque, en el esquema `pos`.

## 1. Supabase (base de datos)

1. Crea un proyecto en https://supabase.com/dashboard.
   - **Región:** East US (North Virginia), la misma de Render.
   - **Contraseña de la base:** genera una larga y guárdala en tu gestor de contraseñas. Se usa en el paso 2.
2. Arriba, en **Connect**, elige **Session pooler** (puerto 5432). No uses "Direct connection", que solo funciona por IPv6, ni "Transaction pooler", que no sirve para Flyway.
3. De esa cadena salen tres datos:

   | Variable en Render | Valor |
   |---|---|
   | `POS_DB_URL` | `jdbc:postgresql://<host del pooler>:5432/postgres?sslmode=require`, por ejemplo `jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres?sslmode=require` |
   | `POS_DB_USER` | `postgres.<referencia del proyecto>`, tal como aparece en la cadena |
   | `POS_DB_PASSWORD` | La contraseña del paso 1 |

No hace falta activar nada más en Supabase: el sistema no usa su API automática, ni Auth ni Realtime.

## 2. Render (servidor)

1. En https://dashboard.render.com: **New → Blueprint**, conecta GitHub y elige el repositorio `pos-gomez`. Render lee `render.yaml`.
2. Te pide las variables marcadas como secretas:

   | Variable | Qué poner |
   |---|---|
   | `POS_DB_URL`, `POS_DB_USER`, `POS_DB_PASSWORD` | Los datos de Supabase. |
   | `POS_OWNER_USERNAME`, `POS_OWNER_PASSWORD` | Usuario y contraseña del primer dueño (mínimo 8 caracteres; mejor una frase larga). |
   | `POS_GOLDAPI_KEY` | Opcional: segunda fuente del precio del oro. Déjala vacía si no la tienes. |

   `POS_JWT_SECRET` la genera Render. `POS_SWAGGER` y `POS_CORS_ORIGINS` ya vienen en el blueprint. Swagger está activo (`true`) mientras se prueba el sistema; pásalo a `false` en `render.yaml` antes de que lo usen clientes reales.
3. **Apply.** El primer despliegue tarda unos minutos: construye la imagen, arranca y crea las tablas.
4. Verifica que `https://<servicio>.onrender.com/actuator/health` responda `{"status":"UP"}`.
5. Inicia sesión con el dueño, cambia la contraseña (`POST /api/auth/password`) y **borra** `POS_OWNER_USERNAME` y `POS_OWNER_PASSWORD` en Render (Environment).

**Despliegues siguientes:** cada push a `main` despliega solo, pero únicamente cuando el CI de GitHub (`mvn verify`) termina en verde (`autoDeployTrigger: checksPass`).

**Cajas:** en cada caja, `POS_CLOUD_URL=https://<servicio>.onrender.com`.

**Web:** el servicio `pos-gomez-web` del mismo `render.yaml` publica el frontend como sitio estático en `https://pos-gomez-web.onrender.com`.

- Render crea el servicio al sincronizar el blueprint con `main`. Si no aparece, entra al blueprint en el panel y dale **Manual Sync**.
- Las llamadas a `/api` pasan por la dirección del sitio y Render las envía al servidor. Por eso no se define `VITE_API_URL`.
- Si el sitio queda con otra dirección (nombre ocupado o dominio propio), el ingreso funciona igual, porque `/api` pasa por el mismo sitio. `POS_CORS_ORIGINS` solo hace falta para llamar al servidor directamente desde otra dirección.
- Las cabeceras de seguridad y las rutas están en `render.yaml`.

## Probar la API con Swagger

1. Abre `https://pos-gomez-server.onrender.com/` y comprueba que diga "Servidor en línea". Si el servicio dormía, tarda 1 a 3 minutos.
2. Abre `https://pos-gomez-server.onrender.com/swagger-ui.html`.
3. En **POST /api/auth/login** → **Try it out**, escribe tu usuario y contraseña y dale **Execute**. Copia el `accessToken` de la respuesta.
4. Arriba, en **Authorize**, pega el token y confirma. Desde ahí puedes probar cualquier endpoint con **Try it out**.
5. El token dura 15 minutos. Cuando venza (401), repite el paso 3.

## Límites del plan gratis

- **Render Free se duerme** después de 15 minutos sin uso. La primera petición lo despierta y tarda 1 a 3 minutos (arranque de Spring con poca CPU).
  - Mientras duerme no corre la consulta automática del precio del oro. Para eso está el botón de consultar ahora (`POST /api/gold/market/refresh`).
  - Las cajas trabajan sin conexión, así que no se bloquean: solo sincronizan más tarde.
  - Para que no se duerma en horario laboral, un monitor externo (por ejemplo UptimeRobot) puede llamar a `/actuator/health` cada 10 minutos de 7 a 19. Un solo servicio despierto todo el mes cabe en las 750 horas gratis.
- **Supabase Free pausa el proyecto** tras 7 días sin actividad. Con uso diario no pasa; si se pausa, se reactiva desde el panel.
- **Copias de seguridad:** el plan gratis de Supabase no deja descargar copias. Hay que programar un `pg_dump` propio (pendiente).
- **Cuándo pasar a pago:** con el primer cliente, Render Starter (sin dormirse y con más CPU) y Supabase Pro (copias diarias). Basta cambiar `plan: free` por `plan: starter` en `render.yaml`.

## Probar la imagen en el PC

```powershell
docker compose up -d
docker build -f backend/server/Dockerfile -t pos-gomez-server backend
docker run --rm -p 18080:8080 --memory 512m --cpus 0.5 -e POS_DB_URL=jdbc:postgresql://host.docker.internal:15432/pos_gomez -e POS_JWT_SECRET=prueba-local-de-al-menos-treinta-y-dos-caracteres pos-gomez-server
```

Medido el 2026-12-02 con 512 MB y media CPU: arranca en unos 46 s y usa unos 300 MB.
