package co.joyeriapos.persistencia.oro;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "leyes")
public class LeyEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "codigo", length = 10, nullable = false)
    String codigo;

    @Column(name = "nombre", length = 60, nullable = false)
    String nombre;

    @Column(name = "pureza_milesimas", nullable = false)
    int purezaMilesimas;

    @Column(name = "activa", nullable = false)
    boolean activa;

    @Column(name = "orden", nullable = false)
    int orden;


    protected LeyEntidad() {
    }
}
