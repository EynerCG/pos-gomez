package co.joyeriapos.aplicacion.metales;

import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.dominio.metales.Tarifa;

import java.util.List;

public class ListarTarifasVigentes {

    private final TarifaRepositorio tarifas;

    public ListarTarifasVigentes(TarifaRepositorio tarifas) {
        this.tarifas = tarifas;
    }

    public List<Tarifa> ejecutar() {
        return tarifas.vigentes();
    }
}
