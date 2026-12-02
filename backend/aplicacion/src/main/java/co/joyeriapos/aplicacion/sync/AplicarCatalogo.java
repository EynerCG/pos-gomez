package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.dominio.inventario.Pieza;

import java.util.Set;
import java.util.UUID;

/**
 * Lado caja: guarda localmente lo que bajó de la nube. Las piezas con ventas locales
 * todavía sin subir no se tocan, para no "desvender" algo que la nube aún no sabe.
 */
public class AplicarCatalogo {

    private final TarifaRepositorio tarifas;
    private final PiezaRepositorio piezas;

    public AplicarCatalogo(TarifaRepositorio tarifas, PiezaRepositorio piezas) {
        this.tarifas = tarifas;
        this.piezas = piezas;
    }

    public void ejecutar(Catalogo catalogo, Set<UUID> piezasConVentasPendientes) {
        for (Catalogo.TarifaDatos tarifa : catalogo.tarifas()) {
            if (!tarifas.existe(tarifa.id())) {
                tarifas.guardar(tarifa.aDominio());
            }
        }
        for (Catalogo.PiezaDatos datos : catalogo.piezas()) {
            if (piezasConVentasPendientes.contains(datos.id())) {
                continue;
            }
            Pieza pieza = datos.aDominio();
            piezas.guardar(pieza);
        }
    }
}
