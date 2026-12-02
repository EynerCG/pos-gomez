package co.joyeriapos.persistencia.seguridad;

/**
 * Tablas del módulo de seguridad (migración V2). Tipos portables (ADR-004): UUID como texto,
 * fechas en milisegundos UTC. Las clases de entidad están en este mismo paquete.
 */
final class Entidades {

    private Entidades() {
    }

    static Long ms(java.time.Instant instante) {
        return instante == null ? null : instante.toEpochMilli();
    }

    static java.time.Instant instante(Long ms) {
        return ms == null ? null : java.time.Instant.ofEpochMilli(ms);
    }

    static String texto(java.util.UUID id) {
        return id == null ? null : id.toString();
    }

    static java.util.UUID uuid(String texto) {
        return texto == null ? null : java.util.UUID.fromString(texto);
    }
}
