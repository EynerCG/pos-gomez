package co.joyeriapos.persistencia.seguridad;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SedeJpa extends JpaRepository<SedeEntidad, String> {
}
