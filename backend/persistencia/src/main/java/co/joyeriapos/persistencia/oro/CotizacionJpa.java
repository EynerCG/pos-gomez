package co.joyeriapos.persistencia.oro;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CotizacionJpa extends JpaRepository<CotizacionEntidad, String> {
    Optional<CotizacionEntidad> findFirstByOrderByFechaMsDesc();
}
