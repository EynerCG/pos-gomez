-- Fase 0: tarifas, piezas y ventas.
-- Tipos portables con la caja (SQLite): UUID como texto, dinero en centavos,
-- peso en miligramos y fechas en milisegundos UTC. Ver docs/decisiones/ADR-004.

CREATE TABLE tarifas (
    id               VARCHAR(36) PRIMARY KEY,
    metal            VARCHAR(20) NOT NULL,
    venta_centavos   BIGINT      NOT NULL CHECK (venta_centavos > 0),
    compra_centavos  BIGINT      NOT NULL CHECK (compra_centavos >= 0),
    vigente_desde_ms BIGINT      NOT NULL,
    CHECK (compra_centavos <= venta_centavos)
);
CREATE INDEX idx_tarifas_metal_vigencia ON tarifas (metal, vigente_desde_ms DESC);

CREATE TABLE piezas (
    id                 VARCHAR(36)  PRIMARY KEY,
    codigo_barras      VARCHAR(32)  NOT NULL UNIQUE,
    descripcion        VARCHAR(200) NOT NULL,
    metal              VARCHAR(20)  NOT NULL,
    pureza_milesimas   INTEGER      NOT NULL CHECK (pureza_milesimas BETWEEN 1 AND 1000),
    peso_mg            BIGINT       NOT NULL CHECK (peso_mg > 0),
    mano_obra_centavos BIGINT       NOT NULL CHECK (mano_obra_centavos >= 0),
    estado             VARCHAR(20)  NOT NULL,
    actualizado_ms     BIGINT       NOT NULL
);

CREATE TABLE ventas (
    id                 VARCHAR(36) PRIMARY KEY,
    clave_idempotencia VARCHAR(36) NOT NULL UNIQUE,
    pieza_id           VARCHAR(36) NOT NULL REFERENCES piezas (id),
    precio_centavos    BIGINT      NOT NULL CHECK (precio_centavos >= 0),
    fecha_ms           BIGINT      NOT NULL,
    estado             VARCHAR(20) NOT NULL
);
CREATE INDEX idx_ventas_fecha ON ventas (fecha_ms DESC);
