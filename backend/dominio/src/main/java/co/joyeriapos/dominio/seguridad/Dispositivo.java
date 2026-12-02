package co.joyeriapos.dominio.seguridad;

import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Una caja (PC) autorizada para trabajar sin conexión y sincronizar con la nube.
 *
 * @param prefijo     letras únicas que encabezan los comprobantes de esta caja (por ejemplo C01-000123):
 *                    así dos cajas sin conexión nunca repiten número
 * @param hashSecreto SHA-256 del secreto con el que la caja se identifica al sincronizar
 */
public record Dispositivo(UUID id, String nombre, UUID sedeId, String prefijo, String hashSecreto, boolean revocado,
                          Instant registrado, Instant ultimaSincronizacion) {

    public Dispositivo {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(sedeId, "sedeId");
        Objects.requireNonNull(hashSecreto, "hashSecreto");
        Objects.requireNonNull(registrado, "registrado");
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("La caja necesita un nombre");
        }
        nombre = nombre.strip();
        if (prefijo == null || !prefijo.matches("[A-Z0-9]{2,6}")) {
            throw new ReglaNegocioException("El prefijo de la caja debe tener de 2 a 6 letras mayúsculas o números");
        }
    }

    public static Dispositivo nuevo(String nombre, UUID sedeId, String prefijo, String hashSecreto, Instant ahora) {
        return new Dispositivo(Ids.nuevo(), nombre, sedeId, prefijo, hashSecreto, false, ahora, null);
    }

    public Dispositivo revocar() {
        return new Dispositivo(id, nombre, sedeId, prefijo, hashSecreto, true, registrado, ultimaSincronizacion);
    }

    public Dispositivo conSincronizacion(Instant ahora) {
        return new Dispositivo(id, nombre, sedeId, prefijo, hashSecreto, revocado, registrado, ahora);
    }
}
