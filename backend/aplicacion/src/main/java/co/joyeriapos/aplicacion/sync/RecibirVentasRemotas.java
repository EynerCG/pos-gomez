package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.aplicacion.sync.ResultadoSincronizacion.Resultado;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.ventas.EstadoVenta;
import co.joyeriapos.dominio.ventas.Venta;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lado nube: recibe las ventas que hicieron las cajas. Conserva el precio con el que se
 * vendió (congelado en la caja) y detecta si la pieza ya se había vendido en otra caja.
 */
public class RecibirVentasRemotas {

    private final PiezaRepositorio piezas;
    private final VentaRepositorio ventas;

    public RecibirVentasRemotas(PiezaRepositorio piezas, VentaRepositorio ventas) {
        this.piezas = piezas;
        this.ventas = ventas;
    }

    public List<ResultadoSincronizacion> ejecutar(List<VentaSincronizable> lote) {
        List<ResultadoSincronizacion> resultados = new ArrayList<>();
        for (VentaSincronizable remota : lote) {
            resultados.add(procesar(remota));
        }
        return resultados;
    }

    private ResultadoSincronizacion procesar(VentaSincronizable remota) {
        if (ventas.porClave(remota.claveIdempotencia()).isPresent()) {
            return new ResultadoSincronizacion(remota.claveIdempotencia(), Resultado.DUPLICADA, null);
        }
        Optional<Pieza> encontrada = piezas.porId(remota.piezaId());
        if (encontrada.isEmpty()) {
            return new ResultadoSincronizacion(remota.claveIdempotencia(), Resultado.RECHAZADA,
                    "La pieza " + remota.piezaId() + " no existe en la nube");
        }
        Pieza pieza = encontrada.get();
        Venta venta = new Venta(remota.id(), remota.claveIdempotencia(), pieza.id(),
                Dinero.cop(remota.precio()), remota.fecha(), EstadoVenta.CONFIRMADA);

        if (!pieza.estaDisponible()) {
            ventas.guardar(venta.conEstado(EstadoVenta.CONFLICTO));
            return new ResultadoSincronizacion(remota.claveIdempotencia(), Resultado.CONFLICTO,
                    "La pieza " + pieza.codigoBarras() + " ya estaba vendida");
        }
        pieza.marcarVendida();
        piezas.guardar(pieza);
        ventas.guardar(venta);
        return new ResultadoSincronizacion(remota.claveIdempotencia(), Resultado.ACEPTADA, null);
    }
}
