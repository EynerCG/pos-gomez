package co.joyeriapos.persistencia.seguridad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuarios")
public class UsuarioEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(length = 40, nullable = false, unique = true)
    String usuario;

    @Column(length = 120, nullable = false)
    String nombre;

    @Column(name = "hash_contrasena", length = 200, nullable = false)
    String hashContrasena;

    @Column(length = 20, nullable = false)
    String rol;

    @Column(name = "sede_id", length = 36)
    String sedeId;

    @Column(nullable = false)
    boolean activo;

    @Column(name = "intentos_fallidos", nullable = false)
    int intentosFallidos;

    @Column(name = "bloqueado_hasta_ms")
    Long bloqueadoHastaMs;

    @Column(name = "actualizado_ms", nullable = false)
    long actualizadoMs;

    protected UsuarioEntidad() {
    }
}
