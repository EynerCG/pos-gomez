package co.joyeriapos.aplicacion.metales;

import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.metales.Tarifa;

import java.time.Clock;

/** Registra una tarifa nueva. Nunca modifica las anteriores: quedan como historial. */
public class ActualizarTarifa {

    private final TarifaRepositorio tarifas;
    private final Clock reloj;

    public ActualizarTarifa(TarifaRepositorio tarifas, Clock reloj) {
        this.tarifas = tarifas;
        this.reloj = reloj;
    }

    public Tarifa ejecutar(MetalBase metal, Dinero ventaGramoPuro, Dinero compraGramoPuro) {
        Tarifa tarifa = Tarifa.nueva(metal, ventaGramoPuro, compraGramoPuro, reloj);
        tarifas.guardar(tarifa);
        return tarifa;
    }
}
