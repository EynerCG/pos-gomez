package co.joyeriapos.aplicacion.ventas;

import co.joyeriapos.aplicacion.EnMemoria;
import co.joyeriapos.aplicacion.NoEncontradoException;
import co.joyeriapos.aplicacion.inventario.NuevaPieza;
import co.joyeriapos.aplicacion.inventario.RegistrarPieza;
import co.joyeriapos.aplicacion.metales.ActualizarTarifa;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.inventario.EstadoPieza;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.precios.CalculadoraPrecio;
import co.joyeriapos.dominio.ventas.Venta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegistrarVentaTest {

    private final Clock reloj = Clock.systemUTC();
    private EnMemoria.Piezas piezas;
    private EnMemoria.Ventas ventas;
    private RegistrarVenta registrarVenta;

    @BeforeEach
    void preparar() {
        piezas = new EnMemoria.Piezas();
        EnMemoria.Tarifas tarifas = new EnMemoria.Tarifas();
        ventas = new EnMemoria.Ventas();
        ConsultarPrecio consultarPrecio = new ConsultarPrecio(piezas, tarifas, new CalculadoraPrecio());
        registrarVenta = new RegistrarVenta(consultarPrecio, piezas, ventas, reloj);

        new ActualizarTarifa(tarifas, reloj).ejecutar(MetalBase.ORO, Dinero.cop("400000"), Dinero.cop("350000"));
        new RegistrarPieza(piezas).ejecutar(new NuevaPieza("10000001", "Anillo 18K", MetalBase.ORO, 750,
                new BigDecimal("5"), new BigDecimal("80000")));
    }

    @Test
    void vendeConPrecioCalculadoYMarcaLaPiezaVendida() {
        Venta venta = registrarVenta.ejecutar(new SolicitudVenta(UUID.randomUUID(), "10000001"));

        assertThat(venta.precio()).isEqualTo(Dinero.cop("1580000"));
        assertThat(piezas.porCodigo("10000001")).get()
                .extracting(p -> p.estado()).isEqualTo(EstadoPieza.VENDIDA);
    }

    @Test
    void reintentoConLaMismaClaveNoDuplica() {
        UUID clave = UUID.randomUUID();
        Venta primera = registrarVenta.ejecutar(new SolicitudVenta(clave, "10000001"));
        Venta segunda = registrarVenta.ejecutar(new SolicitudVenta(clave, "10000001"));

        assertThat(segunda.id()).isEqualTo(primera.id());
        assertThat(ventas.cantidad()).isEqualTo(1);
    }

    @Test
    void noVendeDosVecesLaMismaPieza() {
        registrarVenta.ejecutar(new SolicitudVenta(UUID.randomUUID(), "10000001"));

        assertThatThrownBy(() -> registrarVenta.ejecutar(new SolicitudVenta(UUID.randomUUID(), "10000001")))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void piezaInexistente() {
        assertThatThrownBy(() -> registrarVenta.ejecutar(new SolicitudVenta(UUID.randomUUID(), "99999999")))
                .isInstanceOf(NoEncontradoException.class);
    }
}
