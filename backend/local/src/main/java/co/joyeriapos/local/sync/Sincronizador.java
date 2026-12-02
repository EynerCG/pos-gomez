package co.joyeriapos.local.sync;

import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.aplicacion.sync.AplicarCatalogo;
import co.joyeriapos.aplicacion.sync.AplicarOrganizacion;
import co.joyeriapos.aplicacion.sync.OrganizacionCaja;
import co.joyeriapos.aplicacion.sync.TarifasCaja;
import co.joyeriapos.aplicacion.sync.Catalogo;
import co.joyeriapos.aplicacion.sync.ResultadoSincronizacion;
import co.joyeriapos.aplicacion.sync.VentaSincronizable;
import co.joyeriapos.dominio.ventas.EstadoVenta;
import co.joyeriapos.dominio.ventas.Venta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Sube la cola de salida y luego baja el catálogo. Siempre en ese orden: así la nube
 * conoce primero las ventas de esta caja antes de que la caja acepte su inventario.
 */
@Service
public class Sincronizador {

    private static final Logger log = LoggerFactory.getLogger(Sincronizador.class);

    private final SalidaJpa salida;
    private final VentaRepositorio ventas;
    private final AplicarCatalogo aplicarCatalogo;
    private final AplicarOrganizacion aplicarOrganizacion;
    private final TarifasCaja.Aplicar aplicarTarifas;
    private final ClienteNube nube;
    private final EstadoSincronizacion estado;

    Sincronizador(SalidaJpa salida, VentaRepositorio ventas, AplicarCatalogo aplicarCatalogo,
                  AplicarOrganizacion aplicarOrganizacion, TarifasCaja.Aplicar aplicarTarifas, ClienteNube nube,
                  EstadoSincronizacion estado) {
        this.aplicarTarifas = aplicarTarifas;
        this.salida = salida;
        this.ventas = ventas;
        this.aplicarCatalogo = aplicarCatalogo;
        this.aplicarOrganizacion = aplicarOrganizacion;
        this.nube = nube;
        this.estado = estado;
    }

    @Transactional
    public void sincronizar() {
        try {
            bajarOrganizacion();
            bajarTarifas();
            subirVentas();
            bajarCatalogo();
            estado.exito();
        } catch (RuntimeException e) {
            // Sin internet o nube dormida: la caja sigue funcionando y se reintenta en el próximo ciclo.
            estado.fallo(e.getMessage());
            log.info("Sincronización pendiente: {}", e.getMessage());
        }
    }

    private void subirVentas() {
        List<SalidaEntidad> pendientes = salida.findTop100ByEnviadoMsIsNullOrderByCreadoMsAsc();
        if (pendientes.isEmpty()) {
            return;
        }
        List<VentaSincronizable> lote = pendientes.stream()
                .map(p -> ventas.porId(UUID.fromString(p.ventaId)))
                .flatMap(Optional::stream)
                .map(VentaSincronizable::de)
                .toList();

        List<ResultadoSincronizacion> resultados = nube.post("/api/sync/ventas", lote,
                new ParameterizedTypeReference<>() { });

        Map<UUID, ResultadoSincronizacion> porClave = resultados.stream()
                .collect(Collectors.toMap(ResultadoSincronizacion::claveIdempotencia, Function.identity()));
        long ahora = System.currentTimeMillis();
        for (SalidaEntidad fila : pendientes) {
            Venta venta = ventas.porId(UUID.fromString(fila.ventaId)).orElseThrow();
            ResultadoSincronizacion r = porClave.get(venta.claveIdempotencia());
            fila.intentos++;
            if (r != null && r.resultado().procesada()) {
                fila.enviadoMs = ahora;
                fila.ultimoError = null;
                if (r.resultado() == ResultadoSincronizacion.Resultado.CONFLICTO) {
                    ventas.guardar(venta.conEstado(EstadoVenta.CONFLICTO));
                    log.warn("Venta en conflicto: {}", r.detalle());
                }
            } else {
                fila.ultimoError = r == null ? "Sin respuesta de la nube" : r.detalle();
            }
        }
    }

    /** Primero: si la caja fue revocada, la nube responde 401 aquí y no se sube ni se baja nada. */
    private void bajarOrganizacion() {
        aplicarOrganizacion.ejecutar(nube.get("/api/sync/organizacion", OrganizacionCaja.class));
    }

    private void bajarTarifas() {
        aplicarTarifas.ejecutar(nube.get("/api/sync/tarifas", TarifasCaja.class));
    }

    private void bajarCatalogo() {
        Catalogo catalogo = nube.get("/api/sync/catalogo", Catalogo.class);
        Set<UUID> conVentasPendientes = salida.findTop100ByEnviadoMsIsNullOrderByCreadoMsAsc().stream()
                .map(f -> UUID.fromString(f.piezaId))
                .collect(Collectors.toSet());
        aplicarCatalogo.ejecutar(catalogo, conVentasPendientes);
    }

    public long pendientes() {
        return salida.countByEnviadoMsIsNull();
    }
}
