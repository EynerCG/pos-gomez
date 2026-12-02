package co.joyeriapos.aplicacion.puertos;

import co.joyeriapos.dominio.ventas.Venta;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: ventas. En la caja, el adaptador además deja cada venta nueva en la cola de salida. */
public interface VentaRepositorio {

    Optional<Venta> porId(UUID id);

    Optional<Venta> porClave(UUID claveIdempotencia);

    List<Venta> recientes(int cantidad);

    void guardar(Venta venta);
}
