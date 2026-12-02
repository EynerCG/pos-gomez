# ADR-008: Usuarios, sesiones y cajas

**Estado:** aceptada (2026-12-01)

## Personas
- **Roles:** Dueño (todas las sedes) y Administrador (una sede). La matriz de permisos está en `domain/security/PermissionMatrix`.
- **Contraseñas:** se guardan como hash **Argon2id**, con los parámetros de Spring Security 5.8+ (16 MB de memoria y 2 iteraciones). Mínimo 8 caracteres.
- **Bloqueo:** 5 intentos fallidos bloquean la cuenta 15 minutos. Si el usuario no existe, se verifica igual contra un hash de relleno, para que el tiempo de respuesta no revele qué usuarios existen.
- **Sesión:**
  - **Token de acceso:** JWT firmado con HMAC-SHA256, de 15 minutos. Lleva el usuario, el rol y la sede.
  - **Token de renovación:** aleatorio de 256 bits, dura 30 días y es **de un solo uso**. Si llega uno ya usado, se cierran todas las sesiones de ese usuario.
  - Desactivar un usuario o cambiar su contraseña cierra sus sesiones.
- **Alcance por sede:** cada controlador recibe un `Scope` armado desde el JWT, y los casos de uso exigen el permiso y la sede. Si un administrador pide algo de otra sede, recibe **404**.
- **Primer dueño:** la nube lo crea al arrancar si no hay usuarios y existen `POS_OWNER_USERNAME` y `POS_OWNER_PASSWORD`. No hay endpoint público de instalación.

## Cajas (dispositivos)
- **Registro:** el dueño registra cada caja (`POST /api/stations`) con un prefijo único para sus comprobantes.
  - La respuesta trae un **secreto que se muestra una sola vez**. La nube guarda solo su SHA-256.
- **Identificación:** la caja sincroniza con las cabeceras `X-Station-Id` y `X-Station-Secret`. Una caja revocada recibe 401 y deja de sincronizar.
- **Usuarios en la caja:** la caja baja de `/api/sync/organization` su sede y los usuarios que pueden entrar en ella (los de su sede y los dueños), **con el hash Argon2**.
  - Así valida el ingreso **sin conexión**.
  - El primer ingreso en una caja nueva necesita que haya sincronizado al menos una vez.
  - Un usuario que deja de llegar queda inactivo en la caja.

## Consecuencias
- Los hashes Argon2 viajan a las cajas autorizadas por HTTPS y quedan en su SQLite. Por eso las contraseñas débiles están prohibidas, y una caja perdida se revoca de inmediato.
- Un token de acceso sigue siendo válido hasta 15 minutos después de desactivar al usuario. Es un compromiso aceptado a cambio de no consultar la base en cada petición.
- **Configuración en producción:**
  - `POS_JWT_SECRET`, de al menos 32 caracteres. Si falta, se genera uno temporal y las sesiones se pierden al reiniciar.
  - `POS_SWAGGER=false`.
