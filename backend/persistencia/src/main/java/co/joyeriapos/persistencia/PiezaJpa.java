package co.joyeriapos.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Spring Data: solo lo usa el adaptador {@link PiezaRepositorioJpa}. */
public interface PiezaJpa extends JpaRepository<PiezaEntidad, String> {

    Optional<PiezaEntidad> findByCodigoBarras(String codigoBarras);

    List<PiezaEntidad> findAllByOrderByCodigoBarrasAsc();
}
