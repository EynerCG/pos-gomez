package co.joyeriapos.servidor.sync;

import co.joyeriapos.aplicacion.sync.Catalogo;
import co.joyeriapos.aplicacion.sync.ObtenerCatalogo;
import co.joyeriapos.aplicacion.sync.RecibirVentasRemotas;
import co.joyeriapos.aplicacion.sync.ResultadoSincronizacion;
import co.joyeriapos.aplicacion.sync.VentaSincronizable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Endpoints que usan las cajas para subir lo que hicieron y bajar el catálogo. */
@RestController
@RequestMapping("/api/sync")
class SincronizacionController {

    private final RecibirVentasRemotas recibirVentas;
    private final ObtenerCatalogo obtenerCatalogo;

    SincronizacionController(RecibirVentasRemotas recibirVentas, ObtenerCatalogo obtenerCatalogo) {
        this.recibirVentas = recibirVentas;
        this.obtenerCatalogo = obtenerCatalogo;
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
}
