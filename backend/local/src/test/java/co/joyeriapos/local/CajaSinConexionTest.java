package co.joyeriapos.local;

import co.joyeriapos.aplicacion.inventario.NuevaPieza;
import co.joyeriapos.aplicacion.inventario.RegistrarPieza;
import co.joyeriapos.aplicacion.metales.ActualizarTarifa;
import co.joyeriapos.aplicacion.ventas.RegistrarVenta;
import co.joyeriapos.aplicacion.ventas.SolicitudVenta;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.ventas.Venta;
import co.joyeriapos.aplicacion.seguridad.AutenticacionFallidaException;
import co.joyeriapos.aplicacion.seguridad.Puertos;
import co.joyeriapos.aplicacion.seguridad.ServicioSesiones;
import co.joyeriapos.aplicacion.sync.AplicarOrganizacion;
import co.joyeriapos.aplicacion.sync.OrganizacionCaja;
import co.joyeriapos.dominio.seguridad.Rol;
import co.joyeriapos.dominio.seguridad.Sede;
import co.joyeriapos.dominio.seguridad.Usuario;
import co.joyeriapos.local.sync.Sincronizador;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * La caja vende sin conexión: la venta queda en SQLite y en la cola de salida.
 * La nube apunta a un puerto cerrado para simular que no hay internet.
 */
@SpringBootTest(properties = {
        "pos.sync.habilitado=false",
        "pos.nube.url=http://127.0.0.1:9",
        "server.port=0"
})
class CajaSinConexionTest {

    @DynamicPropertySource
    static void baseTemporal(DynamicPropertyRegistry registro) throws Exception {
        Path carpeta = Files.createTempDirectory("pos-gomez-prueba");
        registro.add("pos.datos", carpeta::toString);
    }

    @Autowired ActualizarTarifa actualizarTarifa;
    @Autowired RegistrarPieza registrarPieza;
    @Autowired RegistrarVenta registrarVenta;
    @Autowired Sincronizador sincronizador;
    @Autowired TransactionTemplate transaccion;
    @Autowired AplicarOrganizacion aplicarOrganizacion;
    @Autowired ServicioSesiones sesiones;
    @Autowired Puertos.CifradorContrasenas cifrador;

    @Test
    void dejaEntrarSinConexionConLosUsuariosQueBajoDeLaNube() {
        Sede sede = Sede.nueva("Centro", "");
        Usuario ana = Usuario.nuevo("ana", "Ana", cifrador.cifrar("clave-de-ana"), Rol.ADMINISTRADOR, sede.id(),
                Instant.now());
        OrganizacionCaja deLaNube = new OrganizacionCaja(UUID.randomUUID(), "C1", sede,
                List.of(OrganizacionCaja.UsuarioCaja.de(ana)));
        transaccion.executeWithoutResult(s -> aplicarOrganizacion.ejecutar(deLaNube));

        // La caja no tiene internet en esta prueba: el ingreso se valida con lo guardado.
        ServicioSesiones.Ingreso ingreso = transaccion.execute(s -> sesiones.ingresar("ana", "clave-de-ana"));
        assertThat(ingreso.usuario().rol()).isEqualTo(Rol.ADMINISTRADOR);
        assertThat(ingreso.acceso().valor()).isNotBlank();

        // Si la nube deja de enviarla (desactivada), la caja ya no la deja entrar.
        transaccion.executeWithoutResult(s -> aplicarOrganizacion.ejecutar(
                new OrganizacionCaja(deLaNube.cajaId(), "C1", sede, List.of())));
        assertThatThrownBy(() -> sesiones.ingresar("ana", "clave-de-ana"))
                .isInstanceOf(AutenticacionFallidaException.class);
    }

    @Test
    void vendeSinInternetYDejaLaVentaEnLaColaDeSalida() {
        Venta venta = transaccion.execute(s -> {
            actualizarTarifa.ejecutar(MetalBase.ORO, Dinero.cop("400000"), Dinero.cop("350000"));
            registrarPieza.ejecutar(new NuevaPieza("30000001", "Cadena 18K", MetalBase.ORO, 750,
                    new BigDecimal("5"), new BigDecimal("80000")));
            return registrarVenta.ejecutar(new SolicitudVenta(UUID.randomUUID(), "30000001"));
        });

        assertThat(venta.precio()).isEqualTo(Dinero.cop("1580000"));
        assertThat(sincronizador.pendientes()).isEqualTo(1);

        // Sin internet: la sincronización falla sin romper nada y la venta sigue pendiente.
        sincronizador.sincronizar();
        assertThat(sincronizador.pendientes()).isEqualTo(1);
    }
}
