package co.joyeriapos.persistencia.seguridad;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsuarioJpa extends JpaRepository<UsuarioEntidad, String> {

    Optional<UsuarioEntidad> findByUsuario(String usuario);
}
