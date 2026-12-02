package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.aplicacion.seguridad.Puertos;
import co.joyeriapos.dominio.seguridad.Usuario;

import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * En la caja: guarda la sede y los usuarios que llegaron de la nube. Los usuarios que ya no vienen
 * (desactivados o movidos de sede) quedan inactivos en la caja y no pueden entrar.
 * Los intentos fallidos y el bloqueo de la caja se conservan: la nube no los conoce.
 */
public class AplicarOrganizacion {

    private final Puertos.SedeRepositorio sedes;
    private final Puertos.UsuarioRepositorio usuarios;
    private final Clock reloj;

    public AplicarOrganizacion(Puertos.SedeRepositorio sedes, Puertos.UsuarioRepositorio usuarios, Clock reloj) {
        this.sedes = sedes;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    public void ejecutar(OrganizacionCaja organizacion) {
        sedes.guardar(organizacion.sede());
        Set<UUID> recibidos = organizacion.usuarios().stream().map(OrganizacionCaja.UsuarioCaja::id)
                .collect(Collectors.toSet());
        for (OrganizacionCaja.UsuarioCaja u : organizacion.usuarios()) {
            Usuario nube = u.aDominio();
            Usuario local = usuarios.porId(u.id()).orElse(null);
            if (local != null) {
                nube = new Usuario(nube.id(), nube.usuario(), nube.nombre(), nube.hashContrasena(), nube.rol(),
                        nube.sedeId(), nube.activo(), local.intentosFallidos(), local.bloqueadoHasta(), nube.actualizado());
            }
            usuarios.guardar(nube);
        }
        for (Usuario local : usuarios.todos()) {
            if (!recibidos.contains(local.id()) && local.activo()) {
                usuarios.guardar(local.conActivo(false, reloj.instant()));
            }
        }
    }
}
