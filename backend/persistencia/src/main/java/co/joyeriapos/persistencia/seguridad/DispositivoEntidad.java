package co.joyeriapos.persistencia.seguridad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "dispositivos")
public class DispositivoEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(length = 120, nullable = false)
    String nombre;

    @Column(name = "sede_id", length = 36, nullable = false)
    String sedeId;

    @Column(length = 6, nullable = false, unique = true)
    String prefijo;

    @Column(name = "hash_secreto", length = 64, nullable = false)
    String hashSecreto;

    @Column(nullable = false)
    boolean revocado;

    @Column(name = "registrado_ms", nullable = false)
    long registradoMs;

    @Column(name = "ultima_sincronizacion_ms")
    Long ultimaSincronizacionMs;

    protected DispositivoEntidad() {
    }
}
