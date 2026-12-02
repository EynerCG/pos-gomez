package co.joyeriapos.servidor.sync;

import co.joyeriapos.aplicacion.sync.Catalogo;
import co.joyeriapos.aplicacion.sync.ObtenerCatalogo;
import co.joyeriapos.aplicacion.sync.RecibirVentasRemotas;
import co.joyeriapos.aplicacion.sync.ResultadoSincronizacion;
import co.joyeriapos.aplicacion.sync.VentaSincronizable;
import co.joyeriapos.aplicacion.seguridad.ServicioOrganizacion;
import co.joyeriapos.aplicacion.sync.OrganizacionCaja;
import co.joyeriapos.aplicacion.sync.TarifasCaja;
import co.joyeriapos.aplicacion.oro.ServicioConfiguracion;
import co.joyeriapos.aplicacion.oro.ServicioTarifas;
import java.util.Objects;
import co.joyeriapos.dominio.seguridad.Dispositivo;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Endpoints que usan las cajas para subir lo que hicieron y bajar el catálogo. */
@RestController
@RequestMapping("/api/sync")
class SincronizacionController {

    private final RecibirVentasRemotas recibirVentas;
    private final ObtenerCatalogo obtenerCatalogo;
    private final ServicioOrganizacion organizacion;
    private final ServicioTarifas tarifas;
    private final ServicioConfiguracion configuracion;

    SincronizacionController(RecibirVentasRemotas recibirVentas, ObtenerCatalogo obtenerCatalogo,
                             ServicioOrganizacion organizacion, ServicioTarifas tarifas,
                             ServicioConfiguracion configuracion) {
        this.tarifas = tarifas;
        this.configuracion = configuracion;
        this.recibirVentas = recibirVentas;
        this.obtenerCatalogo = obtenerCatalogo;
        this.organizacion = organizacion;
    }

    @PostMapping("/ventas")
    @Transactional
    List<ResultadoSincronizacion> subirVentas(@RequestBody List<VentaSincronizable> ventas) {
        return recibirVentas.ejecutar(ventas);
    }

    @GetMapping("/catalogo")
    @Transactional(readOnly = true)
    Catalogo catalogo() {
        return obtenerCatalogo.ejecutar();
    }

    /**
     * Sede de la caja y los usuarios que pueden entrar en ella (los de su sede y los dueños), con el hash
     * Argon2 de su contraseña: así la caja valida el ingreso sin conexión (ADR-008).
     */
    @GetMapping("/organizacion")
    @Transactional(readOnly = true)
    OrganizacionCaja organizacion(@RequestAttribute(SeguridadCajasConfig.ATRIBUTO_CAJA) Dispositivo caja) {
        return OrganizacionCaja.de(caja, organizacion.sedeDeCaja(caja), organizacion.usuariosParaCaja(caja));
    }

    /** Leyes, tarifa vigente de cada una y configuración: lo que la caja necesita para comprar sin conexión. */
    @GetMapping("/tarifas")
    @Transactional(readOnly = true)
    TarifasCaja tarifas() {
        return new TarifasCaja(tarifas.leyes(),
                tarifas.vigentes().stream().map(ServicioTarifas.TarifaVigente::tarifa).filter(Objects::nonNull).toList(),
                configuracion.obtener());
    }
}
