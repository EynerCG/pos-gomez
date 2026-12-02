package co.joyeriapos.servidor.sync;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.aplicacion.sync.ObtenerCatalogo;
import co.joyeriapos.aplicacion.sync.RecibirVentasRemotas;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class SincronizacionConfig {

    @Bean
    RecibirVentasRemotas recibirVentasRemotas(PiezaRepositorio piezas, VentaRepositorio ventas) {
        return new RecibirVentasRemotas(piezas, ventas);
    }

    @Bean
    ObtenerCatalogo obtenerCatalogo(TarifaRepositorio tarifas, PiezaRepositorio piezas) {
        return new ObtenerCatalogo(tarifas, piezas);
    }
}
