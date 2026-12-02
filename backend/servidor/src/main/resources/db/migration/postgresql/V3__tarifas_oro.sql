-- Hito 2: leyes del oro, cotización de referencia, tarifas de compra y configuración.
-- Tipos portables (ADR-004): dinero en centavos, fechas en ms UTC.
-- Porcentajes en centésimas (12,5 % = 1250). USD por onza y TRM en milésimas (3.615,5 = 3615500).

CREATE TABLE leyes (
    id               VARCHAR(36)  PRIMARY KEY,
    codigo           VARCHAR(10)  NOT NULL UNIQUE,
    nombre           VARCHAR(60)  NOT NULL,
    pureza_milesimas INTEGER      NOT NULL CHECK (pureza_milesimas BETWEEN 1 AND 1000),
    activa           BOOLEAN      NOT NULL DEFAULT TRUE,
    orden            INTEGER      NOT NULL DEFAULT 0
);

CREATE TABLE cotizaciones_referencia (
    id                  VARCHAR(36)  PRIMARY KEY,
    gramo_fino_centavos BIGINT       NOT NULL CHECK (gramo_fino_centavos > 0),
    usd_onza_mil        BIGINT,
    trm_mil             BIGINT,
    fuente              VARCHAR(120) NOT NULL,
    fecha_ms            BIGINT       NOT NULL,
    responsable_id      VARCHAR(36)
);
CREATE INDEX idx_cotizaciones_fecha ON cotizaciones_referencia (fecha_ms DESC);

-- Nunca se actualizan: cada cambio de precio es una fila nueva (historial).
CREATE TABLE tarifas_compra (
    id                VARCHAR(36)  PRIMARY KEY,
    ley_id            VARCHAR(36)  NOT NULL REFERENCES leyes (id),
    exacto_centavos   BIGINT       NOT NULL,
    precio_centavos   BIGINT       NOT NULL CHECK (precio_centavos > 0),
    vigente_desde_ms  BIGINT       NOT NULL,
    fuente            VARCHAR(120) NOT NULL,
    responsable_id    VARCHAR(36),
    cotizacion_id     VARCHAR(36),
    margen_centesimas INTEGER
);
CREATE INDEX idx_tarifas_compra_ley ON tarifas_compra (ley_id, vigente_desde_ms DESC);

-- Una sola fila (id = 'EMPRESA'). Si no existe, la aplicación usa los valores por defecto.
CREATE TABLE configuracion (
    id                          VARCHAR(10)  PRIMARY KEY,
    redondeo_tarifa_modo        VARCHAR(10)  NOT NULL,
    redondeo_tarifa_centavos    BIGINT       NOT NULL,
    redondeo_total_modo         VARCHAR(10)  NOT NULL,
    redondeo_total_centavos     BIGINT       NOT NULL,
    margen_compra_centesimas    INTEGER      NOT NULL,
    antiguedad_maxima_min       INTEGER      NOT NULL,
    ajuste_maximo_centesimas    INTEGER      NOT NULL,
    merma_tolerada_centesimas   INTEGER      NOT NULL,
    empresa_nombre              VARCHAR(120) NOT NULL DEFAULT '',
    empresa_nit                 VARCHAR(20)  NOT NULL DEFAULT '',
    empresa_direccion           VARCHAR(200) NOT NULL DEFAULT '',
    empresa_telefono            VARCHAR(30)  NOT NULL DEFAULT '',
    actualizado_ms              BIGINT       NOT NULL
);

-- Leyes iniciales (la pureza se puede ajustar después). IDs fijos para que coincidan en nube y caja.
INSERT INTO leyes (id, codigo, nombre, pureza_milesimas, activa, orden) VALUES ('00000000-0000-7000-8000-000000000001', '24K', 'Oro 24 kilates', 999, TRUE, 1);
INSERT INTO leyes (id, codigo, nombre, pureza_milesimas, activa, orden) VALUES ('00000000-0000-7000-8000-000000000002', '22K', 'Oro 22 kilates', 916, TRUE, 2);
INSERT INTO leyes (id, codigo, nombre, pureza_milesimas, activa, orden) VALUES ('00000000-0000-7000-8000-000000000003', '21K', 'Oro 21 kilates', 875, TRUE, 3);
INSERT INTO leyes (id, codigo, nombre, pureza_milesimas, activa, orden) VALUES ('00000000-0000-7000-8000-000000000004', '18K', 'Oro 18 kilates', 750, TRUE, 4);
INSERT INTO leyes (id, codigo, nombre, pureza_milesimas, activa, orden) VALUES ('00000000-0000-7000-8000-000000000005', '14K', 'Oro 14 kilates', 585, TRUE, 5);
INSERT INTO leyes (id, codigo, nombre, pureza_milesimas, activa, orden) VALUES ('00000000-0000-7000-8000-000000000006', '10K', 'Oro 10 kilates', 417, TRUE, 6);
INSERT INTO leyes (id, codigo, nombre, pureza_milesimas, activa, orden) VALUES ('00000000-0000-7000-8000-000000000007', '9K', 'Oro 9 kilates', 375, TRUE, 7);
