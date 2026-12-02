package co.joyeriapos.servidor.oro;

import co.joyeriapos.api.oro.VistasOro;
import co.joyeriapos.aplicacion.oro.ServicioConfiguracion;
import co.joyeriapos.aplicacion.oro.ServicioTarifas;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.oro.CotizacionReferencia;
import co.joyeriapos.dominio.oro.Ley;
import co.joyeriapos.dominio.seguridad.Alcance;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Cambios de leyes, cotización, tarifas y configuración. Solo en la nube: la caja no fija precios
 * sin conexión (los recibe al sincronizar). Los permisos los aplican los servicios.
 */
@RestController
@RequestMapping("/api")
class OroAdministracionController {

    private final ServicioTarifas tarifas;
    private final ServicioConfiguracion configuracion;

    OroAdministracionController(ServicioTarifas tarifas, ServicioConfiguracion configuracion) {
        this.tarifas = tarifas;
        this.configuracion = configuracion;
    }

    @PostMapping("/oro/leyes")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Ley crearLey(Alcance quien, @Valid @RequestBody DatosLey datos) {
        return tarifas.crearLey(quien, datos.codigo(), datos.nombre(), datos.purezaMilesimas(), datos.orden());
    }

    @PutMapping("/oro/leyes/{id}")
    @Transactional
    Ley actualizarLey(Alcance quien, @PathVariable UUID id, @Valid @RequestBody DatosLey datos) {
        return tarifas.actualizarLey(quien, id, datos.nombre(), datos.purezaMilesimas(),
                datos.activa() == null || datos.activa(), datos.orden());
    }

    /** Se envía USD por onza y TRM, o directamente el precio del gramo fino en pesos. */
    @PostMapping("/oro/cotizaciones")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    CotizacionReferencia registrarCotizacion(Alcance quien, @Valid @RequestBody DatosCotizacion datos) {
        if (datos.gramoFino() != null) {
            return tarifas.registrarCotizacionDirecta(quien, Dinero.cop(datos.gramoFino()), datos.fuente());
        }
        if (datos.usdOnza() == null || datos.trm() == null) {
            throw new ReglaNegocioException("Envía el precio del gramo fino, o el precio por onza (USD) y la TRM");
        }
        return tarifas.registrarCotizacionMercado(quien, datos.usdOnza(), datos.trm(), datos.fuente());
    }

    /** Calcula sin guardar, para revisar antes de aplicar. */
    @PostMapping("/oro/tarifas/previsualizar")
    @Transactional(readOnly = true)
    List<VistasOro.TarifaVista> previsualizar(Alcance quien, @Valid @RequestBody DatosAutocalculo datos) {
        return tarifas.previsualizar(quien, datos.cotizacionId(), datos.margen()).stream()
                .map(VistasOro.TarifaVista::de).toList();
    }

    @PostMapping("/oro/tarifas/autocalcular")
    @Transactional
    List<VistasOro.TarifaVista> autocalcular(Alcance quien, @Valid @RequestBody DatosAutocalculo datos) {
        return tarifas.aplicarAutocalculo(quien, datos.cotizacionId(), datos.margen()).stream()
                .map(VistasOro.TarifaVista::de).toList();
    }

    @PutMapping("/oro/tarifas/{leyId}")
    @Transactional
    VistasOro.TarifaVista fijarManual(Alcance quien, @PathVariable UUID leyId,
                                      @Valid @RequestBody DatosTarifaManual datos) {
        return VistasOro.TarifaVista.de(tarifas.fijarManual(quien, leyId, Dinero.cop(datos.precioGramo()),
                datos.fuente()));
    }

    @PutMapping("/configuracion")
    @Transactional
    VistasOro.ConfiguracionVista actualizarConfiguracion(Alcance quien,
                                                         @Valid @RequestBody VistasOro.ConfiguracionVista datos) {
        return VistasOro.ConfiguracionVista.de(configuracion.actualizar(quien, datos.aDominio(Instant.now())));
    }

    record DatosLey(@NotBlank String codigo, @NotBlank String nombre, @Min(1) @Max(1000) int purezaMilesimas,
                    int orden, Boolean activa) {
    }

    record DatosCotizacion(@Positive BigDecimal usdOnza, @Positive BigDecimal trm, @Positive BigDecimal gramoFino,
                           String fuente) {
    }

    /** @param margen nulo para usar el de la configuración */
    record DatosAutocalculo(@NotNull UUID cotizacionId, BigDecimal margen) {
    }

    record DatosTarifaManual(@NotNull @Positive BigDecimal precioGramo, String fuente) {
    }
}
