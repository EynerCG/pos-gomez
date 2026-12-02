package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;

/**
 * Lado nube. Fase 0: envía el catálogo completo. Pendiente: bajar solo los cambios desde
 * una versión (cursor) y solo el inventario de la sede del dispositivo.
 */
public class ObtenerCatalogo {

    private final TarifaRepositorio tarifas;
    private final PiezaRepositorio piezas;

    public ObtenerCatalogo(TarifaRepositorio tarifas, PiezaRepositorio piezas) {
        this.tarifas = tarifas;
        this.piezas = piezas;
    }

    public Catalogo ejecutar() {
        return new Catalogo(
                tarifas.vigentes().stream().map(Catalogo.TarifaDatos::de).toList(),
                piezas.todas().stream().map(Catalogo.PiezaDatos::de).toList());
    }
}
