package co.joyeriapos.local.sync;

import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.ventas.Venta;
import co.joyeriapos.persistencia.VentaRepositorioJpa;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador de la caja: guarda la venta en SQLite y, en la misma transacción, la deja
 * en la cola de salida. El caso de uso RegistrarVenta no sabe que esto existe.
 */
@Primary
@Repository
class VentaRepositorioConSalida implements VentaRepositorio {

    private final VentaRepositorioJpa ventas;
    private final SalidaJpa salida;

    VentaRepositorioConSalida(VentaRepositorioJpa ventas, SalidaJpa salida) {
        this.ventas = ventas;
        this.salida = salida;
    }

    @Override
    public Optional<Venta> porId(UUID id) {
        return ventas.porId(id);
    }

    @Override
    public Optional<Venta> porClave(UUID claveIdempotencia) {
        return ventas.porClave(claveIdempotencia);
    }

    @Override
    public List<Venta> recientes(int cantidad) {
        return ventas.recientes(cantidad);
    }

    @Override
    public void guardar(Venta venta) {
        boolean nueva = ventas.porId(venta.id()).isEmpty();
        ventas.guardar(venta);
        if (nueva) {
            salida.save(new SalidaEntidad(Ids.nuevo().toString(), venta.id().toString(),
                    venta.piezaId().toString(), System.currentTimeMillis()));
        }
    }
}
