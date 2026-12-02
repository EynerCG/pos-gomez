package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.aplicacion.EnMemoria;
import co.joyeriapos.aplicacion.inventario.NuevaPieza;
import co.joyeriapos.aplicacion.inventario.RegistrarPieza;
import co.joyeriapos.aplicacion.sync.ResultadoSincronizacion.Resultado;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.ventas.EstadoVenta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RecibirVentasRemotasTest {

    private EnMemoria.Piezas piezas;
    private EnMemoria.Ventas ventas;
    private RecibirVentasRemotas recibir;
    private Pieza anillo;

    @BeforeEach
    void preparar() {
        piezas = new EnMemoria.Piezas();
        ventas = new EnMemoria.Ventas();
        recibir = new RecibirVentasRemotas(piezas, ventas);
        anillo = new RegistrarPieza(piezas).ejecutar(new NuevaPieza("10000001", "Anillo", MetalBase.ORO, 750,
                new BigDecimal("5"), BigDecimal.ZERO));
    }

    @Test
    void aceptaConservandoElPrecioDeLaCaja() {
        VentaSincronizable remota = remota(anillo.id(), "1234567");

        assertThat(recibir.ejecutar(List.of(remota))).singleElement()
                .extracting(ResultadoSincronizacion::resultado).isEqualTo(Resultado.ACEPTADA);
        assertThat(ventas.porClave(remota.claveIdempotencia())).get()
                .extracting(v -> v.precio().valor()).isEqualTo(new BigDecimal("1234567.00"));
        assertThat(piezas.porId(anillo.id())).get().matches(p -> !p.estaDisponible());
    }

    @Test
    void reenvioEsDuplicado() {
        VentaSincronizable remota = remota(anillo.id(), "100");
        recibir.ejecutar(List.of(remota));

        assertThat(recibir.ejecutar(List.of(remota))).singleElement()
                .extracting(ResultadoSincronizacion::resultado).isEqualTo(Resultado.DUPLICADA);
        assertThat(ventas.cantidad()).isEqualTo(1);
    }

    @Test
    void dosCajasVendenLaMismaPiezaSinConexion() {
        recibir.ejecutar(List.of(remota(anillo.id(), "100")));
        VentaSincronizable segunda = remota(anillo.id(), "100");

        assertThat(recibir.ejecutar(List.of(segunda))).singleElement()
                .extracting(ResultadoSincronizacion::resultado).isEqualTo(Resultado.CONFLICTO);
        assertThat(ventas.porClave(segunda.claveIdempotencia())).get()
                .extracting(v -> v.estado()).isEqualTo(EstadoVenta.CONFLICTO);
    }

    @Test
    void piezaDesconocidaSeRechazaYSeReintentaDespues() {
        assertThat(recibir.ejecutar(List.of(remota(UUID.randomUUID(), "100")))).singleElement()
                .extracting(ResultadoSincronizacion::resultado).isEqualTo(Resultado.RECHAZADA);
    }

    private static VentaSincronizable remota(UUID piezaId, String precio) {
        return new VentaSincronizable(Ids.nuevo(), UUID.randomUUID(), piezaId, new BigDecimal(precio), Instant.now());
    }
}
