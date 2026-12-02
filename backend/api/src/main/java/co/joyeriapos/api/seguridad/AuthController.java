package co.joyeriapos.api.seguridad;

import co.joyeriapos.aplicacion.seguridad.ServicioOrganizacion;
import co.joyeriapos.aplicacion.seguridad.ServicioSesiones;
import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Rol;
import co.joyeriapos.dominio.seguridad.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/**
 * Ingreso, renovación y cierre de sesión. Existe igual en la nube y en la caja: la caja valida
 * contra los usuarios que bajó de la nube, así deja entrar sin conexión.
 */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final ServicioSesiones sesiones;
    private final ServicioOrganizacion organizacion;

    AuthController(ServicioSesiones sesiones, ServicioOrganizacion organizacion) {
        this.sesiones = sesiones;
        this.organizacion = organizacion;
    }

    /** No lleva @Transactional: un ingreso fallido debe guardar el intento aunque responda 401. */
    @PostMapping("/ingresar")
    RespuestaIngreso ingresar(@Valid @RequestBody Credenciales datos) {
        return RespuestaIngreso.de(sesiones.ingresar(datos.usuario(), datos.contrasena()));
    }

    @PostMapping("/renovar")
    @Transactional(noRollbackFor = RuntimeException.class)
    RespuestaIngreso renovar(@Valid @RequestBody Renovacion datos) {
        return RespuestaIngreso.de(sesiones.renovar(datos.tokenRenovacion()));
    }

    @PostMapping("/salir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void salir(@Valid @RequestBody Renovacion datos) {
        sesiones.salir(datos.tokenRenovacion());
    }

    @GetMapping("/yo")
    Yo yo(Alcance quien) {
        return new Yo(quien.usuarioId(), quien.rol(), quien.sedeId().orElse(null), quien.todasLasSedes());
    }

    @PostMapping("/contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void cambiarContrasena(Alcance quien, @Valid @RequestBody CambioContrasena datos) {
        organizacion.cambiarContrasena(quien, datos.actual(), datos.nueva());
    }

    record Credenciales(@NotBlank String usuario, @NotBlank String contrasena) {
    }

    record Renovacion(@NotBlank String tokenRenovacion) {
    }

    record CambioContrasena(@NotBlank String actual, @NotBlank String nueva) {
    }

    record Yo(UUID usuarioId, Rol rol, UUID sedeId, boolean todasLasSedes) {
    }

    record UsuarioResumen(UUID id, String usuario, String nombre, Rol rol, UUID sedeId) {
        static UsuarioResumen de(Usuario u) {
            return new UsuarioResumen(u.id(), u.usuario(), u.nombre(), u.rol(), u.sedeId());
        }
    }

    record RespuestaIngreso(String tokenAcceso, Instant accesoExpira, String tokenRenovacion,
                            Instant renovacionExpira, UsuarioResumen usuario) {
        static RespuestaIngreso de(ServicioSesiones.Ingreso i) {
            return new RespuestaIngreso(i.acceso().valor(), i.acceso().expira(), i.tokenRenovacion(),
                    i.renovacionExpira(), UsuarioResumen.de(i.usuario()));
        }
    }
}
