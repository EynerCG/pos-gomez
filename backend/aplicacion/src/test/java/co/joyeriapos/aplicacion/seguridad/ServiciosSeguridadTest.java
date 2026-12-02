package co.joyeriapos.aplicacion.seguridad;

import co.joyeriapos.aplicacion.Falsos;
import co.joyeriapos.aplicacion.NoEncontradoException;
import co.joyeriapos.aplicacion.sync.AplicarOrganizacion;
import co.joyeriapos.aplicacion.sync.OrganizacionCaja;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.seguridad.AccesoDenegadoException;
import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Dispositivo;
import co.joyeriapos.dominio.seguridad.FueraDeAlcanceException;
import co.joyeriapos.dominio.seguridad.Rol;
import co.joyeriapos.dominio.seguridad.Sede;
import co.joyeriapos.dominio.seguridad.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServiciosSeguridadTest {

    final Falsos.Reloj reloj = new Falsos.Reloj();
    final Falsos.Sedes sedes = new Falsos.Sedes();
    final Falsos.Usuarios usuarios = new Falsos.Usuarios();
    final Falsos.Sesiones sesiones = new Falsos.Sesiones();
    final Falsos.Dispositivos dispositivos = new Falsos.Dispositivos();
    final Falsos.Auditoria auditoria = new Falsos.Auditoria();
    final Auditor auditor = new Auditor(auditoria, reloj);
    final ServicioOrganizacion organizacion = new ServicioOrganizacion(sedes, usuarios, dispositivos, sesiones,
            new Falsos.Cifrador(), auditor, reloj);
    final ServicioSesiones servicioSesiones = new ServicioSesiones(usuarios, sesiones, new Falsos.Cifrador(),
            new Falsos.Emisor(), reloj);

    Alcance dueno;
    Sede norte;
    Sede sur;

    @BeforeEach
    void instalar() {
        dueno = Alcance.de(organizacion.instalarDueno("dueno", "Dueño", "clave-dueno"));
        norte = organizacion.crearSede(dueno, "Norte", "Calle 1");
        sur = organizacion.crearSede(dueno, "Sur", "");
    }

    Alcance admin(String usuario, Sede sede) {
        return Alcance.de(organizacion.crearUsuario(dueno, usuario, usuario, "clave-" + usuario, Rol.ADMINISTRADOR, sede.id()));
    }

    // ---------- Instalación y organización ----------

    @Test
    void laInstalacionNoSeRepite() {
        assertThatThrownBy(() -> organizacion.instalarDueno("otro", "Otro", "clave-otro"))
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(auditoria.datos).extracting(r -> r.accion()).contains("INSTALAR_DUENO", "CREAR_SEDE");
    }

    @Test
    void contrasenasCortasYUsuariosRepetidosSeRechazan() {
        assertThatThrownBy(() -> organizacion.crearUsuario(dueno, "ana", "Ana", "corta", Rol.ADMINISTRADOR, norte.id()))
                .isInstanceOf(ReglaNegocioException.class);
        admin("ana", norte);
        assertThatThrownBy(() -> admin("ANA", sur)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> organizacion.crearUsuario(dueno, "x1", "X", "clave-larga", Rol.ADMINISTRADOR, UUID.randomUUID()))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void elAdministradorSoloVeSuSedeYNoAdministra() {
        Alcance ana = admin("ana", norte);
        admin("beto", sur);

        assertThat(organizacion.listarSedes(ana)).extracting(Sede::nombre).containsExactly("Norte");
        assertThat(organizacion.listarSedes(dueno)).hasSize(2);
        assertThat(organizacion.listarUsuarios(ana)).extracting(Usuario::usuario).containsExactly("ana");
        assertThat(organizacion.listarUsuarios(dueno)).hasSize(3);
        assertThat(organizacion.sede(ana, norte.id()).nombre()).isEqualTo("Norte");
        assertThatThrownBy(() -> organizacion.sede(ana, sur.id())).isInstanceOf(FueraDeAlcanceException.class);
        assertThatThrownBy(() -> organizacion.sede(dueno, UUID.randomUUID())).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> organizacion.crearSede(ana, "X", "")).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> auditor.consultar(ana, 10)).isInstanceOf(AccesoDenegadoException.class);
        assertThat(auditor.consultar(dueno, 1000)).isNotEmpty();
    }

    @Test
    void desactivarUnUsuarioCierraSusSesionesYNoPuedeEntrar() {
        Alcance ana = admin("ana", norte);
        servicioSesiones.ingresar("ana", "clave-ana");
        assertThatThrownBy(() -> organizacion.cambiarActivo(dueno, dueno.usuarioId(), false))
                .isInstanceOf(ReglaNegocioException.class);

        organizacion.cambiarActivo(dueno, ana.usuarioId(), false);
        assertThat(sesiones.datos.values()).allMatch(Puertos.Sesion::revocada);
        assertThatThrownBy(() -> servicioSesiones.ingresar("ana", "clave-ana"))
                .isInstanceOf(AutenticacionFallidaException.class);

        organizacion.cambiarActivo(dueno, ana.usuarioId(), true);
        assertThat(servicioSesiones.ingresar("ana", "clave-ana").usuario().usuario()).isEqualTo("ana");
    }

    @Test
    void cambiarContrasenaExigeLaActualYCierraSesiones() {
        Alcance ana = admin("ana", norte);
        assertThatThrownBy(() -> organizacion.cambiarContrasena(ana, "mala", "nueva-clave"))
                .isInstanceOf(AutenticacionFallidaException.class);
        organizacion.cambiarContrasena(ana, "clave-ana", "nueva-clave");
        assertThat(servicioSesiones.ingresar("ana", "nueva-clave")).isNotNull();
        assertThatThrownBy(() -> servicioSesiones.ingresar("ana", "clave-ana"))
                .isInstanceOf(AutenticacionFallidaException.class);
    }

    // ---------- Sesiones ----------

    @Test
    void usuarioInexistenteYBloqueoTemporal() {
        assertThatThrownBy(() -> servicioSesiones.ingresar("nadie", "x")).isInstanceOf(AutenticacionFallidaException.class);
        admin("ana", norte);
        for (int i = 0; i < Usuario.MAXIMO_INTENTOS; i++) {
            assertThatThrownBy(() -> servicioSesiones.ingresar("ana", "mala")).isInstanceOf(AutenticacionFallidaException.class);
        }
        assertThatThrownBy(() -> servicioSesiones.ingresar("ana", "clave-ana")).isInstanceOf(AutenticacionFallidaException.class);
        reloj.avanzar(Usuario.BLOQUEO.plusSeconds(1));
        assertThat(servicioSesiones.ingresar("ana", "clave-ana").acceso().valor()).isEqualTo("token-ana");
    }

    @Test
    void renovarRotaElTokenYDetectaReutilizacion() {
        ServicioSesiones.Ingreso primero = servicioSesiones.ingresar("dueno", "clave-dueno");
        ServicioSesiones.Ingreso segundo = servicioSesiones.renovar(primero.tokenRenovacion());
        assertThat(segundo.tokenRenovacion()).isNotEqualTo(primero.tokenRenovacion());

        assertThatThrownBy(() -> servicioSesiones.renovar(primero.tokenRenovacion()))
                .isInstanceOf(AutenticacionFallidaException.class);
        // La reutilización cerró también la sesión nueva.
        assertThatThrownBy(() -> servicioSesiones.renovar(segundo.tokenRenovacion()))
                .isInstanceOf(AutenticacionFallidaException.class);
        assertThatThrownBy(() -> servicioSesiones.renovar(null)).isInstanceOf(AutenticacionFallidaException.class);
    }

    @Test
    void salirYVencimientoInvalidanLaRenovacion() {
        ServicioSesiones.Ingreso a = servicioSesiones.ingresar("dueno", "clave-dueno");
        servicioSesiones.salir(a.tokenRenovacion());
        assertThatThrownBy(() -> servicioSesiones.renovar(a.tokenRenovacion())).isInstanceOf(AutenticacionFallidaException.class);

        ServicioSesiones.Ingreso b = servicioSesiones.ingresar("dueno", "clave-dueno");
        reloj.avanzar(ServicioSesiones.DURACION_RENOVACION.plus(Duration.ofMinutes(1)));
        assertThatThrownBy(() -> servicioSesiones.renovar(b.tokenRenovacion())).isInstanceOf(AutenticacionFallidaException.class);
    }

    // ---------- Cajas ----------

    @Test
    void registrarAutenticarYRevocarUnaCaja() {
        ServicioOrganizacion.CajaRegistrada r = organizacion.registrarCaja(dueno, "Caja 1", norte.id(), " c1 ");
        assertThat(r.dispositivo().prefijo()).isEqualTo("C1");
        assertThatThrownBy(() -> organizacion.registrarCaja(dueno, "Otra", norte.id(), "C1"))
                .isInstanceOf(ReglaNegocioException.class);

        Dispositivo autenticada = organizacion.autenticarCaja(r.dispositivo().id(), r.secreto());
        assertThat(autenticada.ultimaSincronizacion()).isEqualTo(reloj.instant());
        assertThatThrownBy(() -> organizacion.autenticarCaja(r.dispositivo().id(), "otro"))
                .isInstanceOf(AutenticacionFallidaException.class);
        assertThatThrownBy(() -> organizacion.autenticarCaja(null, r.secreto()))
                .isInstanceOf(AutenticacionFallidaException.class);

        Alcance ana = admin("ana", norte);
        Alcance beto = admin("beto", sur);
        assertThat(organizacion.listarCajas(ana)).hasSize(1);
        assertThat(organizacion.listarCajas(beto)).isEmpty();
        assertThat(organizacion.usuariosParaCaja(autenticada)).extracting(Usuario::usuario)
                .containsExactlyInAnyOrder("dueno", "ana");
        assertThat(organizacion.sedeDeCaja(autenticada).nombre()).isEqualTo("Norte");

        assertThatThrownBy(() -> organizacion.revocarCaja(ana, r.dispositivo().id())).isInstanceOf(AccesoDenegadoException.class);
        organizacion.revocarCaja(dueno, r.dispositivo().id());
        assertThatThrownBy(() -> organizacion.autenticarCaja(r.dispositivo().id(), r.secreto()))
                .isInstanceOf(AutenticacionFallidaException.class);
    }

    @Test
    void laCajaGuardaUsuariosConservaSuBloqueoYDesactivaLosQueNoLlegan() {
        Falsos.Sedes sedesCaja = new Falsos.Sedes();
        Falsos.Usuarios usuariosCaja = new Falsos.Usuarios();
        AplicarOrganizacion aplicar = new AplicarOrganizacion(sedesCaja, usuariosCaja, reloj);
        Usuario ana = organizacion.crearUsuario(dueno, "ana", "Ana", "clave-ana", Rol.ADMINISTRADOR, norte.id());

        aplicar.ejecutar(new OrganizacionCaja(UUID.randomUUID(), "C1", norte, List.of(OrganizacionCaja.UsuarioCaja.de(ana))));
        usuariosCaja.guardar(usuariosCaja.porId(ana.id()).orElseThrow().conIntentoFallido(reloj.instant()));
        aplicar.ejecutar(new OrganizacionCaja(UUID.randomUUID(), "C1", norte, List.of(OrganizacionCaja.UsuarioCaja.de(ana))));
        assertThat(usuariosCaja.porId(ana.id()).orElseThrow().intentosFallidos()).isEqualTo(1);

        aplicar.ejecutar(new OrganizacionCaja(UUID.randomUUID(), "C1", norte, List.of()));
        assertThat(usuariosCaja.porId(ana.id()).orElseThrow().activo()).isFalse();
        assertThat(sedesCaja.porId(norte.id())).isPresent();
    }
}
