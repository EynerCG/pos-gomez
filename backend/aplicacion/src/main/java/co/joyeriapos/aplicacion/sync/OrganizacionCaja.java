package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.dominio.seguridad.Dispositivo;
import co.joyeriapos.dominio.seguridad.Rol;
import co.joyeriapos.dominio.seguridad.Sede;
import co.joyeriapos.dominio.seguridad.Usuario;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Lo que la caja baja de la nube sobre su organización: su sede, su prefijo de comprobantes y
 * los usuarios que pueden entrar en ella.
 */
public record OrganizacionCaja(UUID cajaId, String prefijo, Sede sede, List<UsuarioCaja> usuarios) {

    /** Incluye el hash Argon2: la caja lo necesita para validar el ingreso sin conexión. */
    public record UsuarioCaja(UUID id, String usuario, String nombre, String hashContrasena, Rol rol, UUID sedeId,
                              boolean activo, Instant actualizado) {

        public static UsuarioCaja de(Usuario u) {
            return new UsuarioCaja(u.id(), u.usuario(), u.nombre(), u.hashContrasena(), u.rol(), u.sedeId(), u.activo(),
                    u.actualizado());
        }

        public Usuario aDominio() {
            return new Usuario(id, usuario, nombre, hashContrasena, rol, sedeId, activo, 0, null, actualizado);
        }
    }

    public static OrganizacionCaja de(Dispositivo caja, Sede sede, List<Usuario> usuarios) {
        return new OrganizacionCaja(caja.id(), caja.prefijo(), sede, usuarios.stream().map(UsuarioCaja::de).toList());
    }
}
