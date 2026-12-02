package co.joyeriapos.aplicacion.ventas;

import java.util.UUID;

/** La clave de idempotencia la genera la pantalla; si se reintenta la venta con la misma clave, no se duplica. */
public record SolicitudVenta(UUID claveIdempotencia, String codigoBarras) {
}
