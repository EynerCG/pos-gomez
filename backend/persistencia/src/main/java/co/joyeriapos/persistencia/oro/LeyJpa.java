package co.joyeriapos.persistencia.oro;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeyJpa extends JpaRepository<LeyEntidad, String> {
    Optional<LeyEntidad> findByCodigo(String codigo);

    List<LeyEntidad> findAllByOrderByOrdenAscCodigoAsc();
}
