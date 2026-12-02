package co.joyeriapos.local;

import co.joyeriapos.aplicacion.inventario.NuevaPieza;
import co.joyeriapos.aplicacion.inventario.RegistrarPieza;
import co.joyeriapos.aplicacion.metales.ActualizarTarifa;
import co.joyeriapos.aplicacion.ventas.RegistrarVenta;
import co.joyeriapos.aplicacion.ventas.SolicitudVenta;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.ventas.Venta;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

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
