package co.joyeriapos.dominio.seguridad;

import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.util.Objects;
import java.util.UUID;

/** Un local de la compraventa. Cada sede tiene su bóveda, sus cajas y sus administradores. */
public record Sede(UUID id, String nombre, String direccion, boolean activa) {

    public Sede {
        Objects.requireNonNull(id, "id");
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("La sede necesita un nombre");
        }
        nombre = nombre.strip();
        direccion = direccion == null ? "" : direccion.strip();
    }

    public static Sede nueva(String nombre, String direccion) {
        return new Sede(Ids.nuevo(), nombre, direccion, true);
    }
}
