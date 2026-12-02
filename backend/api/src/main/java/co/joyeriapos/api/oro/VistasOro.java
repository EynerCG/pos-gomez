package co.joyeriapos.api.oro;

import co.joyeriapos.aplicacion.oro.ServicioTarifas;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.oro.Configuracion;
import co.joyeriapos.dominio.oro.Precio;
import co.joyeriapos.dominio.oro.Redondeo;
import co.joyeriapos.dominio.oro.TarifaCompra;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Formas JSON de la API del oro. Los valores en pesos van como número con 2 decimales;
 * todo precio muestra el exacto y el redondeado (decisión del 2026-12-01).
 */
public final class VistasOro {

    private VistasOro() {
    }

    public record PrecioVista(BigDecimal exacto, BigDecimal redondeado, BigDecimal diferencia) {
        public static PrecioVista de(Precio p) {
            return new PrecioVista(p.exacto().valor(), p.redondeado().valor(), p.diferencia());
        }
    }

    public record TarifaVista(UUID id, UUID leyId, PrecioVista precioGramo, Instant vigenteDesde, String fuente,
                              UUID responsable, UUID cotizacionId, BigDecimal margen) {
        public static TarifaVista de(TarifaCompra t) {
            return new TarifaVista(t.id(), t.leyId(), PrecioVista.de(t.precioGramo()), t.vigenteDesde(), t.fuente(),
                    t.responsable(), t.cotizacionId(), t.margen());
        }
    }

    public record TarifaVigenteVista(UUID leyId, String codigo, String nombre, int purezaMilesimas, TarifaVista tarifa,
                                     boolean vencida) {
        public static TarifaVigenteVista de(ServicioTarifas.TarifaVigente v) {
            return new TarifaVigenteVista(v.ley().id(), v.ley().codigo(), v.ley().nombre(), v.ley().pureza().milesimas(),
                    v.tarifa() == null ? null : TarifaVista.de(v.tarifa()), v.vencida());
        }
    }

    public record CotizacionVista(UUID leyId, String codigo, BigDecimal gramos, PrecioVista precioGramo,
                                  PrecioVista total, boolean tarifaVencida) {
        public static CotizacionVista de(ServicioTarifas.Cotizacion c) {
            return new CotizacionVista(c.ley().id(), c.ley().codigo(), c.gramos().valor(),
                    PrecioVista.de(c.tarifa().precioGramo()), PrecioVista.de(c.total()), c.tarifaVencida());
        }
    }

    public record RedondeoVista(@NotNull Redondeo.Modo modo, @NotNull @PositiveOrZero BigDecimal multiplo) {
        static RedondeoVista de(Redondeo r) {
            return new RedondeoVista(r.modo(), r.multiplo().valor());
        }

        Redondeo aDominio() {
            return new Redondeo(modo, Dinero.cop(multiplo));
        }
    }

    public record EmpresaVista(String nombre, String nit, String direccion, String telefono) {
    }

    /**
     * @param antiguedadMaximaHoras horas que puede tener la tarifa antes de pedir autorización para comprar
     */
    public record ConfiguracionVista(@NotNull @Valid RedondeoVista redondeoTarifa,
                                     @NotNull @Valid RedondeoVista redondeoTotal,
                                     @NotNull @PositiveOrZero BigDecimal margenCompra,
                                     @Positive int antiguedadMaximaHoras,
                                     @NotNull @PositiveOrZero BigDecimal ajusteMaximo,
                                     @NotNull @PositiveOrZero BigDecimal mermaToleradaFundicion,
                                     @NotNull EmpresaVista empresa,
                                     Instant actualizado) {

        public static ConfiguracionVista de(Configuracion c) {
            return new ConfiguracionVista(RedondeoVista.de(c.redondeoTarifa()), RedondeoVista.de(c.redondeoTotal()),
                    c.margenCompra(), Math.toIntExact(c.antiguedadMaxima().toHours()), c.ajusteMaximo(),
                    c.mermaToleradaFundicion(), new EmpresaVista(c.empresa().nombre(), c.empresa().nit(),
                    c.empresa().direccion(), c.empresa().telefono()), c.actualizado());
        }

        public Configuracion aDominio(Instant ahora) {
            return new Configuracion(redondeoTarifa.aDominio(), redondeoTotal.aDominio(), margenCompra,
                    java.time.Duration.ofHours(antiguedadMaximaHoras), ajusteMaximo, mermaToleradaFundicion,
                    new Configuracion.DatosEmpresa(empresa.nombre(), empresa.nit(), empresa.direccion(),
                            empresa.telefono()), ahora);
        }
    }
}
