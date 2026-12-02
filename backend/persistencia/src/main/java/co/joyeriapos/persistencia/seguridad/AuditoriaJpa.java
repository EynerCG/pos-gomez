package co.joyeriapos.persistencia.seguridad;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditoriaJpa extends JpaRepository<AuditoriaEntidad, String> {

    List<AuditoriaEntidad> findAllByOrderByFechaMsDesc(Pageable pagina);
}
