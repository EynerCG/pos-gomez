package co.joyeriapos.persistencia.seguridad;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DispositivoJpa extends JpaRepository<DispositivoEntidad, String> {

    boolean existsByPrefijo(String prefijo);
}
