package co.joyeriapos.aplicacion.ventas;

import co.joyeriapos.aplicacion.NoEncontradoException;
import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.Tarifa;
import co.joyeriapos.dominio.precios.CalculadoraPrecio;

public class ConsultarPrecio {

    private final PiezaRepositorio piezas;
    private final TarifaRepositorio tarifas;
    private final CalculadoraPrecio calculadora;

    public ConsultarPrecio(PiezaRepositorio piezas, TarifaRepositorio tarifas, CalculadoraPrecio calculadora) {
        this.piezas = piezas;
        this.tarifas = tarifas;
        this.calculadora = calculadora;
    }

    public Cotizacion ejecutar(String codigoBarras) {
        Pieza pieza = piezas.porCodigo(codigoBarras)
                .orElseThrow(() -> new NoEncontradoException("No existe la pieza " + codigoBarras));
        Tarifa tarifa = tarifas.vigente(pieza.metal())
                .orElseThrow(() -> new ReglaNegocioException("No hay tarifa vigente para " + pieza.metal()));
        return new Cotizacion(pieza, tarifa, calculadora.precioVenta(pieza, tarifa));
    }
}
