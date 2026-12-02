package co.joyeriapos.persistencia;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.dominio.inventario.Pieza;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PiezaRepositorioJpa implements PiezaRepositorio {

    private final PiezaJpa jpa;

    PiezaRepositorioJpa(PiezaJpa jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Pieza> porId(UUID id) {
        return jpa.findById(id.toString()).map(Mapeo::aDominio);
    }

    @Override
    public Optional<Pieza> porCodigo(String codigoBarras) {
        return jpa.findByCodigoBarras(codigoBarras.trim()).map(Mapeo::aDominio);
    }

    @Override
    public List<Pieza> todas() {
        return jpa.findAllByOrderByCodigoBarrasAsc().stream().map(Mapeo::aDominio).toList();
    }

    @Override
    public void guardar(Pieza pieza) {
        PiezaEntidad entidad = jpa.findById(pieza.id().toString()).orElseGet(PiezaEntidad::new);
        Mapeo.copiar(pieza, entidad);
        jpa.save(entidad);
    }
}
