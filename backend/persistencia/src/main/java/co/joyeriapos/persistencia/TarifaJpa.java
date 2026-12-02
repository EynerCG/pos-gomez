package co.joyeriapos.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Spring Data: solo lo usa el adaptador {@link TarifaRepositorioJpa}. */
public interface TarifaJpa extends JpaRepository<TarifaEntidad, String> {

    Optional<TarifaEntidad> findFirstByMetalOrderByVigenteDesdeMsDesc(String metal);
}
