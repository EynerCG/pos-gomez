package co.joyeriapos.dominio.oro;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Precio de referencia del gramo de oro fino (puro) en pesos, del que salen las tarifas.
 * Se obtiene del mercado (USD por onza troy y TRM) o se escribe directo.
 *
 * @param usdOnza nulo si el precio del gramo se escribió directo
 * @param trm     nulo si el precio del gramo se escribió directo
 */
public record CotizacionReferencia(UUID id, Dinero gramoFino, BigDecimal usdOnza, BigDecimal trm, String fuente,
                                   Instant fecha, UUID responsable) {

    /** Gramos en una onza troy (valor exacto por definición). */
    public static final BigDecimal GRAMOS_POR_ONZA_TROY = new BigDecimal("31.1034768");

    public CotizacionReferencia {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(gramoFino, "gramoFino");
        Objects.requireNonNull(fecha, "fecha");
        if (gramoFino.valor().signum() == 0) {
            throw new ReglaNegocioException("El precio del gramo fino debe ser mayor a 0");
        }
        if ((usdOnza == null) != (trm == null)) {
            throw new IllegalArgumentException("usdOnza y trm van juntos");
        }
        fuente = fuente == null || fuente.isBlank() ? "Manual" : fuente.strip();
    }

    /** gramo fino = USD por onza × TRM ÷ 31,1034768. */
    public static CotizacionReferencia desdeMercado(BigDecimal usdOnza, BigDecimal trm, String fuente, Instant fecha,
                                                    UUID responsable) {
        if (usdOnza == null || usdOnza.signum() <= 0 || trm == null || trm.signum() <= 0) {
            throw new ReglaNegocioException("El precio por onza y la TRM deben ser mayores a 0");
        }
        BigDecimal gramo = usdOnza.multiply(trm).divide(GRAMOS_POR_ONZA_TROY, MathContext.DECIMAL64);
        return new CotizacionReferencia(Ids.nuevo(), new Dinero(gramo), usdOnza, trm, fuente, fecha, responsable);
    }

    public static CotizacionReferencia directa(Dinero gramoFino, String fuente, Instant fecha, UUID responsable) {
        return new CotizacionReferencia(Ids.nuevo(), gramoFino, null, null, fuente, fecha, responsable);
    }
}
