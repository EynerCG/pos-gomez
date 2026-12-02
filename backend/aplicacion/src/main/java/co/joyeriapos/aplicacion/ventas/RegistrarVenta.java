package co.joyeriapos.aplicacion.ventas;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.ventas.Venta;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Vende una pieza. El mismo caso de uso corre en la nube (PostgreSQL) y en la caja
 * sin conexión (SQLite + cola de salida): solo cambian los adaptadores.
 */
public class RegistrarVenta {

    private final ConsultarPrecio consultarPrecio;
    private final PiezaRepositorio piezas;
    private final VentaRepositorio ventas;
    private final Clock reloj;

    public RegistrarVenta(ConsultarPrecio consultarPrecio, PiezaRepositorio piezas, VentaRepositorio ventas, Clock reloj) {
        this.consultarPrecio = consultarPrecio;
        this.piezas = piezas;
        this.ventas = ventas;
        this.reloj = reloj;
    }

    public Venta ejecutar(SolicitudVenta solicitud) {
        if (solicitud.claveIdempotencia() == null) {
            throw new ReglaNegocioException("La venta necesita una clave de idempotencia");
        }
        Optional<Venta> existente = ventas.porClave(solicitud.claveIdempotencia());
        if (existente.isPresent()) {
            return existente.get();
        }

        Cotizacion cotizacion = consultarPrecio.ejecutar(solicitud.codigoBarras());
        Pieza pieza = cotizacion.pieza();
        pieza.marcarVendida();

        Venta venta = Venta.confirmada(Ids.nuevo(), solicitud.claveIdempotencia(), pieza.id(),
                cotizacion.precio(), Instant.now(reloj));
        piezas.guardar(pieza);
        ventas.guardar(venta);
        return venta;
    }
}
