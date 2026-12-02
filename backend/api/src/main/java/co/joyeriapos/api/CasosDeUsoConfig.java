package co.joyeriapos.api;

import co.joyeriapos.aplicacion.inventario.ListarPiezas;
import co.joyeriapos.aplicacion.inventario.RegistrarPieza;
import co.joyeriapos.aplicacion.metales.ActualizarTarifa;
import co.joyeriapos.aplicacion.metales.ListarTarifasVigentes;
import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.aplicacion.ventas.ConsultarPrecio;
import co.joyeriapos.aplicacion.ventas.ListarVentasRecientes;
import co.joyeriapos.aplicacion.ventas.RegistrarVenta;
import co.joyeriapos.dominio.precios.CalculadoraPrecio;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Conecta los casos de uso (Java puro) con los adaptadores que Spring encuentre.
 * En la caja, VentaRepositorio es el adaptador con cola de salida (@Primary).
 */
@Configuration
public class CasosDeUsoConfig {

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }

    @Bean
    CalculadoraPrecio calculadoraPrecio() {
        return new CalculadoraPrecio();
    }

    @Bean
    ConsultarPrecio consultarPrecio(PiezaRepositorio piezas, TarifaRepositorio tarifas, CalculadoraPrecio calculadora) {
        return new ConsultarPrecio(piezas, tarifas, calculadora);
    }

    @Bean
    RegistrarVenta registrarVenta(ConsultarPrecio consultarPrecio, PiezaRepositorio piezas, VentaRepositorio ventas,
                                  Clock reloj) {
        return new RegistrarVenta(consultarPrecio, piezas, ventas, reloj);
    }

    @Bean
    ListarVentasRecientes listarVentasRecientes(VentaRepositorio ventas) {
        return new ListarVentasRecientes(ventas);
    }

    @Bean
    ActualizarTarifa actualizarTarifa(TarifaRepositorio tarifas, Clock reloj) {
        return new ActualizarTarifa(tarifas, reloj);
    }

    @Bean
    ListarTarifasVigentes listarTarifasVigentes(TarifaRepositorio tarifas) {
        return new ListarTarifasVigentes(tarifas);
    }

    @Bean
    RegistrarPieza registrarPieza(PiezaRepositorio piezas) {
        return new RegistrarPieza(piezas);
    }

    @Bean
    ListarPiezas listarPiezas(PiezaRepositorio piezas) {
        return new ListarPiezas(piezas);
    }
}
