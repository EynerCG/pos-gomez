package co.joyeriapos.api;

import co.joyeriapos.aplicacion.metales.ActualizarTarifa;
import co.joyeriapos.aplicacion.metales.ListarTarifasVigentes;
import co.joyeriapos.aplicacion.seguridad.Auditor;
import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Permiso;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.metales.Tarifa;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tarifas")
class TarifasController {

    private final ListarTarifasVigentes listar;
    private final ActualizarTarifa actualizar;
    private final Auditor auditor;

    TarifasController(ListarTarifasVigentes listar, ActualizarTarifa actualizar, Auditor auditor) {
        this.listar = listar;
        this.actualizar = actualizar;
        this.auditor = auditor;
    }

    @GetMapping
    @Transactional(readOnly = true)
    List<TarifaRespuesta> vigentes() {
        return listar.ejecutar().stream().map(TarifaRespuesta::de).toList();
    }

    @PutMapping("/{metal}")
    @Transactional
    TarifaRespuesta actualizar(Alcance quien, @PathVariable MetalBase metal, @Valid @RequestBody NuevaTarifa datos) {
        // Solo el dueño fija tarifas (matriz de permisos). Se rehace con las tarifas por ley en el hito 2.
        quien.exigir(Permiso.FIJAR_TARIFAS);
        Tarifa tarifa = actualizar.ejecutar(metal, Dinero.cop(datos.ventaGramoPuro()), Dinero.cop(datos.compraGramoPuro()));
        auditor.registrar(quien, null, "FIJAR_TARIFA", "tarifa", tarifa.id(),
                metal + " venta " + datos.ventaGramoPuro() + " compra " + datos.compraGramoPuro());
        return TarifaRespuesta.de(tarifa);
    }

    record NuevaTarifa(@NotNull @PositiveOrZero BigDecimal ventaGramoPuro,
                       @NotNull @PositiveOrZero BigDecimal compraGramoPuro) {
    }

    record TarifaRespuesta(UUID id, MetalBase metal, BigDecimal ventaGramoPuro, BigDecimal compraGramoPuro,
                           Instant vigenteDesde) {
        static TarifaRespuesta de(Tarifa t) {
            return new TarifaRespuesta(t.id(), t.metal(), t.ventaGramoPuro().valor(), t.compraGramoPuro().valor(),
                    t.vigenteDesde());
        }
    }
}
