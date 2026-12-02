package co.joyeriapos.persistencia.seguridad;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SesionJpa extends JpaRepository<SesionEntidad, String> {

    Optional<SesionEntidad> findByHashToken(String hashToken);

    @Modifying
    @Query("update SesionEntidad s set s.revocada = true where s.usuarioId = :usuarioId")
    void revocarTodas(@Param("usuarioId") String usuarioId);
}
