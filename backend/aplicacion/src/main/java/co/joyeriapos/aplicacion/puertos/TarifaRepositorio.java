package co.joyeriapos.aplicacion.puertos;

import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.metales.Tarifa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: historial de tarifas. La vigente es la más reciente por metal. */
public interface TarifaRepositorio {

    Optional<Tarifa> vigente(MetalBase metal);

    List<Tarifa> vigentes();

    boolean existe(UUID id);

    void guardar(Tarifa tarifa);
}
