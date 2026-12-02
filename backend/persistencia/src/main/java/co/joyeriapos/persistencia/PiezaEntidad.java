package co.joyeriapos.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Tipos portables entre PostgreSQL y SQLite: UUID como texto, dinero en centavos,
 * peso en miligramos y fechas en milisegundos (ver docs/decisiones/ADR-004).
 */
@Entity
@Table(name = "piezas")
public class PiezaEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "codigo_barras", length = 32, nullable = false, unique = true)
    String codigoBarras;

    @Column(length = 200, nullable = false)
    String descripcion;

    @Column(length = 20, nullable = false)
    String metal;

    @Column(name = "pureza_milesimas", nullable = false)
    int purezaMilesimas;

    @Column(name = "peso_mg", nullable = false)
    long pesoMg;

    @Column(name = "mano_obra_centavos", nullable = false)
    long manoObraCentavos;

    @Column(length = 20, nullable = false)
    String estado;

    @Column(name = "actualizado_ms", nullable = false)
    long actualizadoMs;

    protected PiezaEntidad() {
    }
}
