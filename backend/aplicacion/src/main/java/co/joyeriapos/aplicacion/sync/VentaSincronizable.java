package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.dominio.ventas.Venta;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Venta hecha en una caja (posiblemente sin conexión) que viaja a la nube. */
public record VentaSincronizable(UUID id, UUID claveIdempotencia, UUID piezaId, BigDecimal precio, Instant fecha) {

    public static VentaSincronizable de(Venta venta) {
        return new VentaSincronizable(venta.id(), venta.claveIdempotencia(), venta.piezaId(),
                venta.precio().valor(), venta.fecha());
    }
}
