package co.joyeriapos.api.oro;

import co.joyeriapos.aplicacion.oro.PuertosOro;
import co.joyeriapos.aplicacion.oro.ServicioConfiguracion;
import co.joyeriapos.aplicacion.oro.ServicioTarifas;
import co.joyeriapos.aplicacion.seguridad.Auditor;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.oro.CotizacionReferencia;
import co.joyeriapos.dominio.oro.Ley;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Consultas de leyes, tarifas y configuración. Existen igual en la nube y en la caja (en la caja
 * responden con lo último que bajó de la nube). Cualquier usuario con sesión las puede ver.
 */
@RestController
@RequestMapping("/api")
class OroConsultasController {

    private final ServicioTarifas tarifas;
    private final ServicioConfiguracion configuracion;

    OroConsultasController(ServicioTarifas tarifas, ServicioConfiguracion configuracion) {
        this.tarifas = tarifas;
        this.configuracion = configuracion;
    }

    @GetMapping("/oro/leyes")
    @Transactional(readOnly = true)
    List<Ley> leyes() {
        return tarifas.leyes();
    }

    /** Tarifa vigente de cada ley activa; {@code vencida} indica que hay que pedir autorización para comprar. */
    @GetMapping("/oro/tarifas")
    @Transactional(readOnly = true)
    List<VistasOro.TarifaVigenteVista> vigentes() {
        return tarifas.vigentes().stream().map(VistasOro.TarifaVigenteVista::de).toList();
    }

    @GetMapping("/oro/tarifas/{leyId}/historial")
    @Transactional(readOnly = true)
    List<VistasOro.TarifaVista> historial(@PathVariable UUID leyId, @RequestParam(defaultValue = "50") int limite) {
        return tarifas.historial(leyId, limite).stream().map(VistasOro.TarifaVista::de).toList();
    }

    @GetMapping("/oro/cotizacion")
    @Transactional(readOnly = true)
    ResponseEntity<CotizacionReferencia> ultimaCotizacion() {
        return ResponseEntity.of(tarifas.ultimaCotizacion());
    }

    /** Simulador: cuánto se pagaría por un peso de oro de una ley (exacto y redondeado). */
    @GetMapping("/oro/cotizar")
    @Transactional(readOnly = true)
    VistasOro.CotizacionVista cotizar(@RequestParam UUID leyId, @RequestParam BigDecimal gramos) {
        return VistasOro.CotizacionVista.de(tarifas.cotizar(leyId, new Gramos(gramos)));
    }

    @GetMapping("/configuracion")
    @Transactional(readOnly = true)
    VistasOro.ConfiguracionVista configuracion() {
        return VistasOro.ConfiguracionVista.de(configuracion.obtener());
    }

    /** Casos de uso del oro (los usan la nube y la caja). */
    @Configuration
    static class CasosDeUsoOro {

        @Bean
        ServicioConfiguracion servicioConfiguracion(PuertosOro.ConfiguracionRepositorio repositorio, Auditor auditor,
                                                    Clock reloj) {
            return new ServicioConfiguracion(repositorio, auditor, reloj);
        }

        @Bean
        ServicioTarifas servicioTarifas(PuertosOro.LeyRepositorio leyes, PuertosOro.CotizacionRepositorio cotizaciones,
                                        PuertosOro.TarifaCompraRepositorio tarifas, ServicioConfiguracion configuracion,
                                        Auditor auditor, Clock reloj) {
            return new ServicioTarifas(leyes, cotizaciones, tarifas, configuracion, auditor, reloj);
        }
    }
}
