package co.joyeriapos.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Spring Data: solo lo usa el adaptador {@link VentaRepositorioJpa}. */
public interface VentaJpa extends JpaRepository<VentaEntidad, String> {

    Optional<VentaEntidad> findByClaveIdempotencia(String claveIdempotencia);

    List<VentaEntidad> findTop50ByOrderByFechaMsDesc();
}
