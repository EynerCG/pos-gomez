package co.joyeriapos.persistencia;

import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.dominio.ventas.Venta;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class VentaRepositorioJpa implements VentaRepositorio {

    private final VentaJpa jpa;

    VentaRepositorioJpa(VentaJpa jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Venta> porId(UUID id) {
        return jpa.findById(id.toString()).map(Mapeo::aDominio);
    }

    @Override
    public Optional<Venta> porClave(UUID claveIdempotencia) {
        return jpa.findByClaveIdempotencia(claveIdempotencia.toString()).map(Mapeo::aDominio);
    }

    @Override
    public List<Venta> recientes(int cantidad) {
        return jpa.findTop50ByOrderByFechaMsDesc().stream().limit(cantidad).map(Mapeo::aDominio).toList();
    }

    @Override
    public void guardar(Venta venta) {
        VentaEntidad entidad = jpa.findById(venta.id().toString()).orElseGet(VentaEntidad::new);
        Mapeo.copiar(venta, entidad);
        jpa.save(entidad);
    }
}
