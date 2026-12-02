package co.joyeriapos.dominio.oro;

import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Ley del oro que compra el negocio (24K, 18K…). Cada ley tiene una sola pureza: la que se guarda
 * es la que se muestra y la que se usa en todos los cálculos.
 *
 * @param codigo corto y único, en mayúsculas (por ejemplo "18K")
 * @param orden  posición en las listas (de mayor a menor pureza)
 */
public record Ley(UUID id, String codigo, String nombre, Pureza pureza, boolean activa, int orden) {

    public Ley {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(pureza, "pureza");
        codigo = codigo == null ? "" : codigo.strip().toUpperCase(Locale.ROOT);
        if (!codigo.matches("[A-Z0-9]{1,10}")) {
            throw new ReglaNegocioException("El código de la ley debe tener de 1 a 10 letras o números");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("La ley necesita un nombre");
        }
        nombre = nombre.strip();
    }

    public static Ley nueva(String codigo, String nombre, Pureza pureza, int orden) {
        return new Ley(Ids.nuevo(), codigo, nombre, pureza, true, orden);
    }

    public Ley con(String nuevoNombre, Pureza nuevaPureza, boolean nuevaActiva, int nuevoOrden) {
        return new Ley(id, codigo, nuevoNombre, nuevaPureza, nuevaActiva, nuevoOrden);
    }
}
