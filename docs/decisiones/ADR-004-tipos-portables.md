# ADR-004: Tipos de columna portables entre PostgreSQL y SQLite

**Estado:** aceptada (2026-12-01)

**Contexto:** SQLite guarda decimales como REAL (pierde precisión) y no tiene UUID ni timestamp nativos.

**Decisión:** UUID como `VARCHAR(36)`, dinero en **centavos** (`BIGINT`), peso en **miligramos** (`BIGINT`), fechas en **milisegundos UTC** (`BIGINT`). El dominio sigue usando `BigDecimal` (`Money`, `Grams`) e `Instant`; la conversión está en `persistence/Columns` y los adaptadores JPA.

**Consecuencias:** cero errores de redondeo por la base y el mismo esquema en ambos motores. Las consultas SQL a mano deben dividir entre 100 / 1000.
