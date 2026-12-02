package co.joyeriapos.persistencia.seguridad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sedes")
public class SedeEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(length = 120, nullable = false)
    String nombre;

    @Column(length = 200, nullable = false)
    String direccion;

    @Column(nullable = false)
    boolean activa;

    protected SedeEntidad() {
    }
}
