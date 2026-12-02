package co.joyeriapos.persistencia;

import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.metales.Tarifa;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class TarifaRepositorioJpa implements TarifaRepositorio {

    private final TarifaJpa jpa;

    TarifaRepositorioJpa(TarifaJpa jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Tarifa> vigente(MetalBase metal) {
        return jpa.findFirstByMetalOrderByVigenteDesdeMsDesc(metal.name()).map(Mapeo::aDominio);
    }

    @Override
    public List<Tarifa> vigentes() {
        return Arrays.stream(MetalBase.values()).map(this::vigente).flatMap(Optional::stream).toList();
    }

    @Override
    public boolean existe(UUID id) {
        return jpa.existsById(id.toString());
    }

    @Override
    public void guardar(Tarifa tarifa) {
        TarifaEntidad entidad = new TarifaEntidad();
        Mapeo.copiar(tarifa, entidad);
        jpa.save(entidad);
    }
}
