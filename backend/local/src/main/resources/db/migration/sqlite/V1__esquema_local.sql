-- Mismo modelo que la nube (ver servidor/.../V1__esquema_inicial.sql) más la cola de salida.
-- Tipos portables: UUID como texto, dinero en centavos, peso en miligramos, fechas en ms UTC.

CREATE TABLE tarifas (
    id               VARCHAR(36) PRIMARY KEY,
    metal            VARCHAR(20) NOT NULL,
    venta_centavos   BIGINT      NOT NULL,
    compra_centavos  BIGINT      NOT NULL,
    vigente_desde_ms BIGINT      NOT NULL
);
CREATE INDEX idx_tarifas_metal_vigencia ON tarifas (metal, vigente_desde_ms DESC);

CREATE TABLE piezas (
    id                 VARCHAR(36)  PRIMARY KEY,
    codigo_barras      VARCHAR(32)  NOT NULL UNIQUE,
    descripcion        VARCHAR(200) NOT NULL,
    metal              VARCHAR(20)  NOT NULL,
    pureza_milesimas   INTEGER      NOT NULL,
    peso_mg            BIGINT       NOT NULL,
    mano_obra_centavos BIGINT       NOT NULL,
    estado             VARCHAR(20)  NOT NULL,
    actualizado_ms     BIGINT       NOT NULL
);

CREATE TABLE ventas (
    id                 VARCHAR(36) PRIMARY KEY,
    clave_idempotencia VARCHAR(36) NOT NULL UNIQUE,
    pieza_id           VARCHAR(36) NOT NULL,
    precio_centavos    BIGINT      NOT NULL,
    fecha_ms           BIGINT      NOT NULL,
    estado             VARCHAR(20) NOT NULL
);
CREATE INDEX idx_ventas_fecha ON ventas (fecha_ms DESC);

-- Cola de salida: ventas hechas en esta caja que la nube todavía no confirma.
CREATE TABLE cola_salida (
    id           VARCHAR(36)  PRIMARY KEY,
    venta_id     VARCHAR(36)  NOT NULL UNIQUE,
    pieza_id     VARCHAR(36)  NOT NULL,
    creado_ms    BIGINT       NOT NULL,
    enviado_ms   BIGINT,
    intentos     INTEGER      NOT NULL DEFAULT 0,
    ultimo_error VARCHAR(500)
);
CREATE INDEX idx_cola_salida_pendientes ON cola_salida (enviado_ms, creado_ms);
