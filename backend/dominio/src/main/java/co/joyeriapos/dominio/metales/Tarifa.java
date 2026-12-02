package co.joyeriapos.dominio.metales;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Tarifa del gramo de metal puro (24K / 999). Nunca se sobrescribe: cada cambio
 * crea una tarifa nueva y la vigente es la más reciente.
 *
 * @param ventaGramoPuro  precio de venta en mostrador por gramo de metal puro
 * @param compraGramoPuro precio de retoma (compra al cliente) por gramo de metal puro
 */
public record Tarifa(UUID id, MetalBase metal, Dinero ventaGramoPuro, Dinero compraGramoPuro, Instant vigenteDesde) {

    public Tarifa {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(metal, "metal");
        Objects.requireNonNull(ventaGramoPuro, "ventaGramoPuro");
        Objects.requireNonNull(compraGramoPuro, "compraGramoPuro");
        Objects.requireNonNull(vigenteDesde, "vigenteDesde");
        if (ventaGramoPuro.equals(Dinero.CERO)) {
            throw new ReglaNegocioException("El precio de venta del gramo debe ser mayor a 0");
        }
        if (compraGramoPuro.esMayorQue(ventaGramoPuro)) {
            throw new ReglaNegocioException("El precio de compra no puede superar el de venta");
        }
    }

    public static Tarifa nueva(MetalBase metal, Dinero venta, Dinero compra, Clock reloj) {
        return new Tarifa(Ids.nuevo(), metal, venta, compra, Instant.now(reloj));
    }
}
