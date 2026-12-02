package co.joyeriapos.dominio.oro;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalculadoraTarifasTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");
    private final Ley ley18 = Ley.nueva("18K", "Oro 18 kilates", new Pureza(750), 4);

    @Test
    void gramoFinoDesdeElMercado() {
        // Dato real observado: 3.615,5 USD/oz con TRM 3.437,49.
        CotizacionReferencia c = CotizacionReferencia.desdeMercado(new BigDecimal("3615.5"),
                new BigDecimal("3437.49"), "Mercado", AHORA, null);
        // 3.615,5 × 3.437,49 ÷ 31,1034768 = 399.577,36 (Jeloda mostró 399.577 redondeado al peso).
        assertThat(c.gramoFino()).isEqualTo(Dinero.cop("399577.36"));
    }

    @Test
    void precioExactoDeUnaLeyConMargen() {
        Dinero exacto = CalculadoraTarifas.precioGramoExacto(Dinero.cop("399577.38"), ley18, new BigDecimal("12"));
        // 399.577,38 × 0,750 × 0,88 = 263.721,07
        assertThat(exacto).isEqualTo(Dinero.cop("263721.07"));
        assertThat(CalculadoraTarifas.precioGramoExacto(Dinero.cop("399577.38"), ley18, BigDecimal.ZERO))
                .isEqualTo(Dinero.cop("299683.04"));
    }

    @Test
    void redondeoHaciaAbajoHaciaArribaOExacto() {
        Dinero exacto = Dinero.cop("1152459.98");
        assertThat(Redondeo.NINGUNO.aplicar(exacto)).isEqualTo(exacto);
        assertThat(new Redondeo(Redondeo.Modo.ABAJO, Dinero.cop("100")).aplicar(exacto)).isEqualTo(Dinero.cop("1152400"));
        assertThat(new Redondeo(Redondeo.Modo.ARRIBA, Dinero.cop("100")).aplicar(exacto)).isEqualTo(Dinero.cop("1152500"));
        assertThat(new Redondeo(Redondeo.Modo.ABAJO, Dinero.cop("50")).aplicar(exacto)).isEqualTo(Dinero.cop("1152450"));
        // Un valor ya múltiplo no cambia en ningún sentido.
        assertThat(new Redondeo(Redondeo.Modo.ARRIBA, Dinero.cop("100")).aplicar(Dinero.cop("5000"))).isEqualTo(Dinero.cop("5000"));
        assertThat(new Redondeo(Redondeo.Modo.ABAJO, Dinero.cop("100")).precio(exacto).diferencia())
                .isEqualByComparingTo("-59.98");
    }

    @Test
    void valorDeUnaCompraConPrecioExactoYRedondeado() {
        TarifaCompra tarifa = TarifaCompra.manual(ley18.id(), Dinero.cop("263720.82"), Redondeo.NINGUNO, null, AHORA, null);
        Precio total = CalculadoraTarifas.valorCompra(tarifa, Gramos.de("4.37"),
                new Redondeo(Redondeo.Modo.ABAJO, Dinero.cop("100")));
        assertThat(total.exacto()).isEqualTo(Dinero.cop("1152459.98"));
        assertThat(total.redondeado()).isEqualTo(Dinero.cop("1152400"));
    }

    @Test
    void autocalculoGuardaExactoYRedondeado() {
        CotizacionReferencia c = CotizacionReferencia.directa(Dinero.cop("399577.38"), "Manual", AHORA, null);
        TarifaCompra t = CalculadoraTarifas.autocalcular(c, ley18, new BigDecimal("12"),
                new Redondeo(Redondeo.Modo.ARRIBA, Dinero.cop("100")), AHORA, null);
        assertThat(t.precioGramo().exacto()).isEqualTo(Dinero.cop("263721.07"));
        assertThat(t.precio()).isEqualTo(Dinero.cop("263800"));
        assertThat(t.cotizacionId()).isEqualTo(c.id());
    }

    @Test
    void validaciones() {
        assertThatThrownBy(() -> new Redondeo(Redondeo.Modo.ABAJO, Dinero.CERO)).isInstanceOf(ReglaNegocioException.class);
        Configuracion base = Configuracion.porDefecto(AHORA);
        assertThatThrownBy(() -> new Configuracion(base.redondeoTarifa(), base.redondeoTotal(), new BigDecimal("100"),
                base.antiguedadMaxima(), base.ajusteMaximo(), base.mermaToleradaFundicion(), base.empresa(), AHORA))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> CotizacionReferencia.desdeMercado(BigDecimal.ZERO, BigDecimal.ONE, null, AHORA, null))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
