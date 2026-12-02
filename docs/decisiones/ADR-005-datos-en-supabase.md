# ADR-005: Supabase solo como PostgreSQL y Storage

**Estado:** aceptada (2026-12-01)

**Decisión:** región `us-east-1` (misma que Render), conexión por el pooler en modo sesión, tablas en el esquema `joyeria` (nunca `public`), Hikari con pocas conexiones. No se usan Supabase Auth, PostgREST, Realtime ni Edge Functions: eso lo hace Spring.

**Desarrollo:** PostgreSQL 16 en Docker (`docker compose up -d`, puerto 15432).
