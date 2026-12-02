# ADR-001: Monolito modular en lugar de microservicios

**Estado:** aceptada (2026-12-01)

**Contexto:** equipo pequeño, Render Free alcanza para un solo servicio y TrackFlow mostró el costo de operar 3 APIs con RabbitMQ.

**Decisión:** una sola API desplegable con módulos de negocio (`metales`, `inventario`, `ventas`, ...). Spring Modulith verificará fronteras cuando haya más módulos. RabbitMQ solo si un módulo se separa.

**Consecuencias:** un despliegue, una base, menos costo. Hay que cuidar que los módulos no se acoplen por dentro.
