package co.joyeriapos.servidor.organizacion;

import co.joyeriapos.aplicacion.seguridad.Auditor;
import co.joyeriapos.aplicacion.seguridad.ServicioOrganizacion;
import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Dispositivo;
import co.joyeriapos.dominio.seguridad.RegistroAuditoria;
import co.joyeriapos.dominio.seguridad.Rol;
import co.joyeriapos.dominio.seguridad.Sede;
import co.joyeriapos.dominio.seguridad.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Sedes, usuarios, cajas y auditoría. Solo existe en la nube: la caja no crea usuarios ni sedes
 * (los recibe al sincronizar). Los permisos y el filtro por sede los aplica {@link ServicioOrganizacion}.
 */
@RestController
@RequestMapping("/api")
class OrganizacionController {

    private final ServicioOrganizacion organizacion;
    private final Auditor auditor;

    OrganizacionController(ServicioOrganizacion organizacion, Auditor auditor) {
        this.organizacion = organizacion;
        this.auditor = auditor;
    }

    // ---------- Sedes ----------

    @GetMapping("/sedes")
    @Transactional(readOnly = true)
    List<Sede> sedes(Alcance quien) {
        return organizacion.listarSedes(quien);
    }

    @GetMapping("/sedes/{id}")
    @Transactional(readOnly = true)
    Sede sede(Alcance quien, @PathVariable UUID id) {
        return organizacion.sede(quien, id);
    }

    @PostMapping("/sedes")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Sede crearSede(Alcance quien, @Valid @RequestBody NuevaSede datos) {
        return organizacion.crearSede(quien, datos.nombre(), datos.direccion());
    }

    // ---------- Usuarios ----------

    @GetMapping("/usuarios")
    @Transactional(readOnly = true)
    List<UsuarioVista> usuarios(Alcance quien) {
        return organizacion.listarUsuarios(quien).stream().map(UsuarioVista::de).toList();
    }

    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    UsuarioVista crearUsuario(Alcance quien, @Valid @RequestBody NuevoUsuario datos) {
        return UsuarioVista.de(organizacion.crearUsuario(quien, datos.usuario(), datos.nombre(), datos.contrasena(),
                datos.rol(), datos.sedeId()));
    }

    @PostMapping("/usuarios/{id}/activo")
    @Transactional
    UsuarioVista cambiarActivo(Alcance quien, @PathVariable UUID id, @RequestParam boolean valor) {
        return UsuarioVista.de(organizacion.cambiarActivo(quien, id, valor));
    }

    // ---------- Cajas ----------

    @GetMapping("/cajas")
    @Transactional(readOnly = true)
    List<CajaVista> cajas(Alcance quien) {
        return organizacion.listarCajas(quien).stream().map(CajaVista::de).toList();
    }

    /** Devuelve el secreto una sola vez: se copia en la configuración de la caja (POS_CAJA_SECRETO). */
    @PostMapping("/cajas")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    CajaRegistrada registrarCaja(Alcance quien, @Valid @RequestBody NuevaCaja datos) {
        ServicioOrganizacion.CajaRegistrada r = organizacion.registrarCaja(quien, datos.nombre(), datos.sedeId(),
                datos.prefijo());
        return new CajaRegistrada(CajaVista.de(r.dispositivo()), r.secreto());
    }

    @PostMapping("/cajas/{id}/revocar")
    @Transactional
    CajaVista revocarCaja(Alcance quien, @PathVariable UUID id) {
        return CajaVista.de(organizacion.revocarCaja(quien, id));
    }

    // ---------- Auditoría ----------

    @GetMapping("/auditoria")
    @Transactional(readOnly = true)
    List<RegistroAuditoria> auditoria(Alcance quien, @RequestParam(defaultValue = "100") int limite) {
        return auditor.consultar(quien, limite);
    }

    record NuevaSede(@NotBlank String nombre, String direccion) {
    }

    record NuevoUsuario(@NotBlank String usuario, @NotBlank String nombre, @NotBlank String contrasena,
                        @NotNull Rol rol, UUID sedeId) {
    }

    record NuevaCaja(@NotBlank String nombre, @NotNull UUID sedeId, @NotBlank String prefijo) {
    }

    /** Nunca expone el hash de la contraseña. */
    record UsuarioVista(UUID id, String usuario, String nombre, Rol rol, UUID sedeId, boolean activo,
                        Instant bloqueadoHasta) {
        static UsuarioVista de(Usuario u) {
            return new UsuarioVista(u.id(), u.usuario(), u.nombre(), u.rol(), u.sedeId(), u.activo(), u.bloqueadoHasta());
        }
    }

    /** Nunca expone el hash del secreto. */
    record CajaVista(UUID id, String nombre, UUID sedeId, String prefijo, boolean revocada, Instant registrada,
                     Instant ultimaSincronizacion) {
        static CajaVista de(Dispositivo d) {
            return new CajaVista(d.id(), d.nombre(), d.sedeId(), d.prefijo(), d.revocado(), d.registrado(),
                    d.ultimaSincronizacion());
        }
    }

    record CajaRegistrada(CajaVista caja, String secreto) {
    }
}
