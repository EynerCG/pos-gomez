package co.joyeriapos.api;

import co.joyeriapos.aplicacion.inventario.ListarPiezas;
import co.joyeriapos.aplicacion.inventario.NuevaPieza;
import co.joyeriapos.aplicacion.inventario.RegistrarPieza;
import co.joyeriapos.aplicacion.ventas.ConsultarPrecio;
import co.joyeriapos.aplicacion.ventas.Cotizacion;
import co.joyeriapos.dominio.inventario.EstadoPieza;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.MetalBase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/piezas")
class PiezasController {

    private final ListarPiezas listar;
    private final RegistrarPieza registrar;
    private final ConsultarPrecio consultarPrecio;

    PiezasController(ListarPiezas listar, RegistrarPieza registrar, ConsultarPrecio consultarPrecio) {
        this.listar = listar;
        this.registrar = registrar;
        this.consultarPrecio = consultarPrecio;
    }

    @GetMapping
    @Transactional(readOnly = true)
    List<PiezaRespuesta> todas() {
        return listar.ejecutar().stream().map(PiezaRespuesta::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    PiezaRespuesta registrar(@Valid @RequestBody NuevaPiezaRequest datos) {
        return PiezaRespuesta.de(registrar.ejecutar(new NuevaPieza(datos.codigoBarras(), datos.descripcion(),
                datos.metal(), datos.purezaMilesimas(), datos.pesoGramos(), datos.manoObra())));
    }

    @GetMapping("/{codigoBarras}/precio")
    @Transactional(readOnly = true)
    CotizacionRespuesta precio(@PathVariable String codigoBarras) {
        Cotizacion c = consultarPrecio.ejecutar(codigoBarras);
        return new CotizacionRespuesta(PiezaRespuesta.de(c.pieza()), c.precio().valor(), c.tarifa().vigenteDesde());
    }

    record NuevaPiezaRequest(@NotBlank @Size(max = 32) String codigoBarras,
                             @NotBlank @Size(max = 200) String descripcion,
                             @NotNull MetalBase metal,
                             @Min(1) @Max(1000) int purezaMilesimas,
                             @NotNull @Positive BigDecimal pesoGramos,
                             @NotNull @PositiveOrZero BigDecimal manoObra) {
    }

    record PiezaRespuesta(UUID id, String codigoBarras, String descripcion, MetalBase metal, int purezaMilesimas,
                          BigDecimal pesoGramos, BigDecimal manoObra, EstadoPieza estado) {
        static PiezaRespuesta de(Pieza p) {
            return new PiezaRespuesta(p.id(), p.codigoBarras(), p.descripcion(), p.metal(), p.pureza().milesimas(),
                    p.peso().valor(), p.manoObra().valor(), p.estado());
        }
    }

    /** Incluye la fecha de la tarifa: la caja sin conexión la muestra para saber qué tan vieja es. */
    record CotizacionRespuesta(PiezaRespuesta pieza, BigDecimal precio, Instant tarifaVigenteDesde) {
    }
}
