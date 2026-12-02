package co.joyeriapos.local.sync;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.aplicacion.oro.PuertosOro;
import co.joyeriapos.aplicacion.oro.ServicioConfiguracion;
import co.joyeriapos.aplicacion.seguridad.Puertos;
import co.joyeriapos.aplicacion.sync.TarifasCaja;
import co.joyeriapos.aplicacion.sync.AplicarCatalogo;
import co.joyeriapos.aplicacion.sync.AplicarOrganizacion;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;

@Configuration
class SincronizacionLocalConfig {

    @Bean
    AplicarCatalogo aplicarCatalogo(TarifaRepositorio tarifas, PiezaRepositorio piezas) {
        return new AplicarCatalogo(tarifas, piezas);
    }

    @Bean
    AplicarOrganizacion aplicarOrganizacion(Puertos.SedeRepositorio sedes, Puertos.UsuarioRepositorio usuarios,
                                            Clock reloj) {
        return new AplicarOrganizacion(sedes, usuarios, reloj);
    }

    @Bean
    TarifasCaja.Aplicar aplicarTarifas(PuertosOro.LeyRepositorio leyes, PuertosOro.TarifaCompraRepositorio tarifas,
                                       ServicioConfiguracion configuracion) {
        return new TarifasCaja.Aplicar(leyes, tarifas, configuracion);
    }

    /** Ciclo automático. Se desactiva en pruebas con pos.sync.habilitado=false. */
    @Configuration
    @ConditionalOnProperty(name = "pos.sync.habilitado", havingValue = "true", matchIfMissing = true)
    static class CicloAutomatico {

        private final Sincronizador sincronizador;

        CicloAutomatico(Sincronizador sincronizador) {
            this.sincronizador = sincronizador;
        }

        @Scheduled(initialDelayString = "${pos.sync.retraso-inicial-ms:3000}",
                fixedDelayString = "${pos.sync.intervalo-ms:10000}")
        void ejecutar() {
            sincronizador.sincronizar();
        }
    }
}
