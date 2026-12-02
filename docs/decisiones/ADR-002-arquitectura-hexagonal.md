# ADR-002: Arquitectura hexagonal con dominio puro

**Estado:** aceptada (2026-12-01)

**Decisión:** módulos Maven `dominio` (Java puro) → `aplicacion` (casos de uso + puertos) → adaptadores `persistencia` (JPA), `api` (REST), `servidor` (nube) y `local` (caja). Las dependencias apuntan hacia el dominio.

**Por qué:** el mismo caso de uso corre en la nube (PostgreSQL) y en la caja sin conexión (SQLite). Las reglas se prueban en milisegundos sin base de datos.

**Consecuencias:** más código de mapeo entidad ↔ dominio. En CRUD sin reglas se puede simplificar.
