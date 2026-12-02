package co.joyeriapos.api;

import co.joyeriapos.aplicacion.ventas.ListarVentasRecientes;
import co.joyeriapos.aplicacion.ventas.RegistrarVenta;
import co.joyeriapos.aplicacion.ventas.SolicitudVenta;
import co.joyeriapos.dominio.ventas.EstadoVenta;
import co.joyeriapos.dominio.ventas.Venta;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ventas")
class VentasController {

    private final RegistrarVenta registrarVenta;
    private final ListarVentasRecientes listarRecientes;

    VentasController(RegistrarVenta registrarVenta, ListarVentasRecientes listarRecientes) {
        this.registrarVenta = registrarVenta;
        this.listarRecientes = listarRecientes;
    }

    @PostMapping
    @Transactional
    VentaRespuesta vender(@Valid @RequestBody VentaRequest datos) {
        return VentaRespuesta.de(registrarVenta.ejecutar(
                new SolicitudVenta(datos.claveIdempotencia(), datos.codigoBarras())));
    }

    @GetMapping
    @Transactional(readOnly = true)
    List<VentaRespuesta> recientes() {
        return listarRecientes.ejecutar().stream().map(VentaRespuesta::de).toList();
    }

    record VentaRequest(@NotNull UUID claveIdempotencia, @NotBlank String codigoBarras) {
    }

    record VentaRespuesta(UUID id, UUID claveIdempotencia, UUID piezaId, BigDecimal precio, Instant fecha,
                          EstadoVenta estado) {
        static VentaRespuesta de(Venta v) {
            return new VentaRespuesta(v.id(), v.claveIdempotencia(), v.piezaId(), v.precio().valor(), v.fecha(),
                    v.estado());
        }
    }
}
