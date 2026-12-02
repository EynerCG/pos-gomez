package co.joyeriapos.dominio.ventas;

import co.joyeriapos.dominio.comun.Dinero;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Venta de una pieza. El precio queda congelado al momento de vender.
 *
 * @param claveIdempotencia la genera quien inicia la venta; reintentos con la misma clave no duplican
 */
public record Venta(UUID id, UUID claveIdempotencia, UUID piezaId, Dinero precio, Instant fecha, EstadoVenta estado) {

    public Venta {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(claveIdempotencia, "claveIdempotencia");
        Objects.requireNonNull(piezaId, "piezaId");
        Objects.requireNonNull(precio, "precio");
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(estado, "estado");
    }

    public static Venta confirmada(UUID id, UUID claveIdempotencia, UUID piezaId, Dinero precio, Instant fecha) {
        return new Venta(id, claveIdempotencia, piezaId, precio, fecha, EstadoVenta.CONFIRMADA);
    }

    public Venta conEstado(EstadoVenta nuevoEstado) {
        return new Venta(id, claveIdempotencia, piezaId, precio, fecha, nuevoEstado);
    }
}
