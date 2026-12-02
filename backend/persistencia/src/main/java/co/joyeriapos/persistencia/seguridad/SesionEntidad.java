package co.joyeriapos.persistencia.seguridad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sesiones")
public class SesionEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "usuario_id", length = 36, nullable = false)
    String usuarioId;

    @Column(name = "hash_token", length = 64, nullable = false, unique = true)
    String hashToken;

    @Column(name = "creada_ms", nullable = false)
    long creadaMs;

    @Column(name = "expira_ms", nullable = false)
    long expiraMs;

    @Column(nullable = false)
    boolean revocada;

    @Column(name = "reemplazada_por", length = 36)
    String reemplazadaPor;

    protected SesionEntidad() {
    }
}
