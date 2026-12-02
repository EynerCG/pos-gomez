package co.joyeriapos.dominio.precios;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.Tarifa;

/**
 * Precio de venta de una pieza por gramo:
 * gramos × tarifa del gramo puro × pureza + mano de obra, redondeado al peso.
 * Esta es la única implementación: la usan la nube y cada caja sin conexión.
 */
public final class CalculadoraPrecio {

    public Dinero precioVenta(Pieza pieza, Tarifa tarifa) {
        if (pieza.metal() != tarifa.metal()) {
            throw new ReglaNegocioException(
                    "La tarifa es de " + tarifa.metal() + " pero la pieza es de " + pieza.metal());
        }
        Dinero valorMetal = tarifa.ventaGramoPuro()
                .por(pieza.peso().valor().multiply(pieza.pureza().factor()));
        return valorMetal.mas(pieza.manoObra()).redondearAlPeso();
    }
}
