-- Hito 1: sedes, usuarios, sesiones, cajas y auditoría.
-- Tipos portables (ADR-004): UUID como texto y fechas en milisegundos UTC.

CREATE TABLE sedes (
    id        VARCHAR(36)  PRIMARY KEY,
    nombre    VARCHAR(120) NOT NULL,
    direccion VARCHAR(200) NOT NULL DEFAULT '',
    activa    BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE usuarios (
    id                 VARCHAR(36)  PRIMARY KEY,
    usuario            VARCHAR(40)  NOT NULL UNIQUE,
    nombre             VARCHAR(120) NOT NULL,
    hash_contrasena    VARCHAR(200) NOT NULL,
    rol                VARCHAR(20)  NOT NULL CHECK (rol IN ('DUENO', 'ADMINISTRADOR')),
    sede_id            VARCHAR(36)  REFERENCES sedes (id),
    activo             BOOLEAN      NOT NULL DEFAULT TRUE,
    intentos_fallidos  INTEGER      NOT NULL DEFAULT 0 CHECK (intentos_fallidos >= 0),
    bloqueado_hasta_ms BIGINT,
    actualizado_ms     BIGINT       NOT NULL,
    -- El administrador siempre tiene sede; el dueño nunca (ve todas).
    CHECK ((rol = 'ADMINISTRADOR' AND sede_id IS NOT NULL) OR (rol = 'DUENO' AND sede_id IS NULL))
);

CREATE TABLE sesiones (
    id              VARCHAR(36) PRIMARY KEY,
    usuario_id      VARCHAR(36) NOT NULL REFERENCES usuarios (id),
    hash_token      VARCHAR(64) NOT NULL UNIQUE,
    creada_ms       BIGINT      NOT NULL,
    expira_ms       BIGINT      NOT NULL,
    revocada        BOOLEAN     NOT NULL DEFAULT FALSE,
    reemplazada_por VARCHAR(36)
);
CREATE INDEX idx_sesiones_usuario ON sesiones (usuario_id);

CREATE TABLE dispositivos (
    id                       VARCHAR(36)  PRIMARY KEY,
    nombre                   VARCHAR(120) NOT NULL,
    sede_id                  VARCHAR(36)  NOT NULL REFERENCES sedes (id),
    prefijo                  VARCHAR(6)   NOT NULL UNIQUE,
    hash_secreto             VARCHAR(64)  NOT NULL,
    revocado                 BOOLEAN      NOT NULL DEFAULT FALSE,
    registrado_ms            BIGINT       NOT NULL,
    ultima_sincronizacion_ms BIGINT
);

-- Solo se insertan registros: la aplicación nunca actualiza ni borra la auditoría.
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
