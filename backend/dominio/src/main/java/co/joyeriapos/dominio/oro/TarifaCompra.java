package co.joyeriapos.dominio.oro;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Precio al que el negocio compra el gramo de una ley. Nunca se modifica: cada cambio es una
 * tarifa nueva y la vigente es la más reciente, así queda el historial completo.
 *
 * @param precioGramo  exacto (al centavo) y redondeado según la configuración de la tarifa
 * @param cotizacionId referencia de la que salió; nula si se fijó a mano
 * @param margen       porcentaje de margen aplicado al autocalcular; nulo si se fijó a mano
 */
public record TarifaCompra(UUID id, UUID leyId, Precio precioGramo, Instant vigenteDesde, String fuente,
                           UUID responsable, UUID cotizacionId, BigDecimal margen) {

    public TarifaCompra {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(leyId, "leyId");
        Objects.requireNonNull(precioGramo, "precioGramo");
        Objects.requireNonNull(vigenteDesde, "vigenteDesde");
        if (precioGramo.redondeado().valor().signum() == 0) {
            throw new ReglaNegocioException("El precio de compra del gramo debe ser mayor a 0");
        }
        fuente = fuente == null || fuente.isBlank() ? "Manual" : fuente.strip();
    }

    public static TarifaCompra manual(UUID leyId, Dinero exacto, Redondeo redondeo, String fuente, Instant ahora,
                                      UUID responsable) {
        return new TarifaCompra(Ids.nuevo(), leyId, redondeo.precio(exacto), ahora, fuente, responsable, null, null);
    }

    /** Precio que se paga por gramo: el redondeado. */
    public Dinero precio() {
        return precioGramo.redondeado();
    }

    public Duration edad(Instant ahora) {
        return Duration.between(vigenteDesde, ahora);
    }
}
