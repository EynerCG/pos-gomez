package co.joyeriapos.aplicacion.ventas;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.Tarifa;

/** Precio calculado de una pieza con la tarifa usada (para mostrar su fecha en la caja). */
public record Cotizacion(Pieza pieza, Tarifa tarifa, Dinero precio) {
}
