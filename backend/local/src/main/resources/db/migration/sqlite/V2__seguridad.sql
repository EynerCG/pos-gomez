-- Hito 1 en la caja. Mismas tablas que la nube (ver servidor/.../V2__seguridad.sql).
-- Usuarios y sedes llegan de la nube al sincronizar; con ellos la caja deja entrar sin conexión.
-- SQLite guarda BOOLEAN como 0/1.

CREATE TABLE sedes (
    id        VARCHAR(36)  PRIMARY KEY,
    nombre    VARCHAR(120) NOT NULL,
    direccion VARCHAR(200) NOT NULL DEFAULT '',
    activa    BOOLEAN      NOT NULL DEFAULT 1
);

CREATE TABLE usuarios (
    id                 VARCHAR(36)  PRIMARY KEY,
    usuario            VARCHAR(40)  NOT NULL UNIQUE,
    nombre             VARCHAR(120) NOT NULL,
    hash_contrasena    VARCHAR(200) NOT NULL,
    rol                VARCHAR(20)  NOT NULL,
    sede_id            VARCHAR(36),
    activo             BOOLEAN      NOT NULL DEFAULT 1,
    intentos_fallidos  INTEGER      NOT NULL DEFAULT 0,
    bloqueado_hasta_ms BIGINT,
    actualizado_ms     BIGINT       NOT NULL
);

CREATE TABLE sesiones (
    id              VARCHAR(36) PRIMARY KEY,
    usuario_id      VARCHAR(36) NOT NULL,
    hash_token      VARCHAR(64) NOT NULL UNIQUE,
    creada_ms       BIGINT      NOT NULL,
    expira_ms       BIGINT      NOT NULL,
    revocada        BOOLEAN     NOT NULL DEFAULT 0,
    reemplazada_por VARCHAR(36)
);
CREATE INDEX idx_sesiones_usuario ON sesiones (usuario_id);

CREATE TABLE dispositivos (
    id                       VARCHAR(36)  PRIMARY KEY,
    nombre                   VARCHAR(120) NOT NULL,
    sede_id                  VARCHAR(36)  NOT NULL,
    prefijo                  VARCHAR(6)   NOT NULL UNIQUE,
    hash_secreto             VARCHAR(64)  NOT NULL,
    revocado                 BOOLEAN      NOT NULL DEFAULT 0,
    registrado_ms            BIGINT       NOT NULL,
    ultima_sincronizacion_ms BIGINT
);

CREATE TABLE auditoria (
    id         VARCHAR(36)   PRIMARY KEY,
    fecha_ms   BIGINT        NOT NULL,
    usuario_id VARCHAR(36),
    sede_id    VARCHAR(36),
    accion     VARCHAR(40)   NOT NULL,
    entidad    VARCHAR(40)   NOT NULL,
    entidad_id VARCHAR(36),
    detalle    VARCHAR(1000) NOT NULL DEFAULT ''
);
CREATE INDEX idx_auditoria_fecha ON auditoria (fecha_ms DESC);
