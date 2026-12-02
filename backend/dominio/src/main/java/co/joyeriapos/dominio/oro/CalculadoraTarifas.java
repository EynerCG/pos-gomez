package co.joyeriapos.dominio.oro;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.Ids;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.util.UUID;

/**
 * Cálculos de precio del oro. Viven en el dominio (no en la interfaz) para que la nube y la caja
 * den exactamente el mismo resultado, sin errores de punto flotante.
 */
public final class CalculadoraTarifas {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private CalculadoraTarifas() {
    }

    /**
     * Precio exacto de compra del gramo de una ley:
     * gramo fino × pureza × (1 − margen ÷ 100).
     */
    public static Dinero precioGramoExacto(Dinero gramoFino, Ley ley, BigDecimal margen) {
        BigDecimal factorMargen = BigDecimal.ONE.subtract(margen.divide(CIEN, MathContext.DECIMAL64));
        return new Dinero(gramoFino.valor().multiply(ley.pureza().factor()).multiply(factorMargen));
    }

    /** Tarifa de una ley calculada desde la cotización de referencia, con el redondeo configurado. */
    public static TarifaCompra autocalcular(CotizacionReferencia cotizacion, Ley ley, BigDecimal margen,
                                            Redondeo redondeo, Instant ahora, UUID responsable) {
        Dinero exacto = precioGramoExacto(cotizacion.gramoFino(), ley, margen);
        return new TarifaCompra(Ids.nuevo(), ley.id(), redondeo.precio(exacto), ahora, cotizacion.fuente(), responsable,
                cotizacion.id(), margen);
    }

    /**
     * Valor a pagar por un peso de oro de una ley: gramos × precio del gramo (ya redondeado en la tarifa),
     * y luego el redondeo del total.
     */
    public static Precio valorCompra(TarifaCompra tarifa, Gramos gramos, Redondeo redondeoTotal) {
        Dinero exacto = new Dinero(tarifa.precio().valor().multiply(gramos.valor()));
        return redondeoTotal.precio(exacto);
    }
}
