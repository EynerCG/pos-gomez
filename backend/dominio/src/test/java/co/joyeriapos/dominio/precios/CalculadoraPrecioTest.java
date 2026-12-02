package co.joyeriapos.dominio.precios;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.metales.Tarifa;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalculadoraPrecioTest {

    private final CalculadoraPrecio calculadora = new CalculadoraPrecio();

    @Test
    void anilloDeOro18kDe5GramosConManoDeObra() {
        Pieza anillo = pieza(MetalBase.ORO, 750, "5", "80000");
        Tarifa oro = tarifa(MetalBase.ORO, "400000");

        // 5 g × 400.000 × 0,750 = 1.500.000 + 80.000
        assertThat(calculadora.precioVenta(anillo, oro)).isEqualTo(Dinero.cop("1580000"));
    }

    @Test
    void redondeaAlPesoMitadHaciaArriba() {
        Pieza cadena = pieza(MetalBase.PLATA, 925, "2.5", "0");
        Tarifa plata = tarifa(MetalBase.PLATA, "5000.40");

        // 2,5 g × 5.000,40 × 0,925 = 11.563,425 → 11.563
        assertThat(calculadora.precioVenta(cadena, plata)).isEqualTo(Dinero.cop("11563"));
    }

    @Test
    void rechazaTarifaDeOtroMetal() {
        Pieza anillo = pieza(MetalBase.ORO, 750, "5", "0");
        Tarifa plata = tarifa(MetalBase.PLATA, "5000");

        assertThatThrownBy(() -> calculadora.precioVenta(anillo, plata))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void tarifaNoPermiteCompraMayorQueVenta() {
        assertThatThrownBy(() -> new Tarifa(Ids.nuevo(), MetalBase.ORO,
                Dinero.cop("100"), Dinero.cop("200"), Instant.now()))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void retomaEnCeroEsValida() {
        // En Jeloda un 0% de margen se convertía en 12% por usar `valor || 12`.
        Tarifa tarifa = new Tarifa(Ids.nuevo(), MetalBase.ORO, Dinero.cop("400000"), Dinero.CERO, Instant.now());
        assertThat(tarifa.compraGramoPuro()).isEqualTo(Dinero.CERO);
    }

    private static Pieza pieza(MetalBase metal, int pureza, String gramos, String manoObra) {
        return Pieza.nueva(Ids.nuevo(), "10000001", "Pieza de prueba", metal,
                new Pureza(pureza), Gramos.de(gramos), Dinero.cop(manoObra));
    }

    private static Tarifa tarifa(MetalBase metal, String ventaGramoPuro) {
        return new Tarifa(Ids.nuevo(), metal, Dinero.cop(ventaGramoPuro), Dinero.CERO, Instant.now());
    }
}
