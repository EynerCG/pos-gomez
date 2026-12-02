package co.joyeriapos.persistencia.oro;

import co.joyeriapos.aplicacion.oro.PuertosOro;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.oro.Configuracion;
import co.joyeriapos.dominio.oro.CotizacionReferencia;
import co.joyeriapos.dominio.oro.Ley;
import co.joyeriapos.dominio.oro.Precio;
import co.joyeriapos.dominio.oro.Redondeo;
import co.joyeriapos.dominio.oro.TarifaCompra;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptadores JPA de tarifas del oro y configuración (nube y caja). */
@Configuration
public class RepositoriosOro {

    static final String ID_CONFIGURACION = "EMPRESA";

    @Bean
    PuertosOro.LeyRepositorio leyRepositorio(LeyJpa jpa) {
        return new PuertosOro.LeyRepositorio() {
            public void guardar(Ley l) {
                LeyEntidad e = jpa.findById(l.id().toString()).orElseGet(LeyEntidad::new);
                e.id = l.id().toString();
                e.codigo = l.codigo();
                e.nombre = l.nombre();
                e.purezaMilesimas = l.pureza().milesimas();
                e.activa = l.activa();
                e.orden = l.orden();
                jpa.save(e);
            }

            public Optional<Ley> porId(UUID id) {
                return jpa.findById(id.toString()).map(RepositoriosOro::ley);
            }

            public Optional<Ley> porCodigo(String codigo) {
                return jpa.findByCodigo(codigo).map(RepositoriosOro::ley);
            }

            public List<Ley> todas() {
                return jpa.findAllByOrderByOrdenAscCodigoAsc().stream().map(RepositoriosOro::ley).toList();
            }
        };
    }

    @Bean
    PuertosOro.CotizacionRepositorio cotizacionRepositorio(CotizacionJpa jpa) {
        return new PuertosOro.CotizacionRepositorio() {
            public void guardar(CotizacionReferencia c) {
                CotizacionEntidad e = new CotizacionEntidad();
                e.id = c.id().toString();
                e.gramoFinoCentavos = c.gramoFino().centavos();
                e.usdOnzaMil = c.usdOnza() == null ? null : milesimas(c.usdOnza());
                e.trmMil = c.trm() == null ? null : milesimas(c.trm());
                e.fuente = c.fuente();
                e.fechaMs = c.fecha().toEpochMilli();
                e.responsableId = texto(c.responsable());
                jpa.save(e);
            }

            public Optional<CotizacionReferencia> porId(UUID id) {
                return jpa.findById(id.toString()).map(RepositoriosOro::cotizacion);
            }

            public Optional<CotizacionReferencia> ultima() {
                return jpa.findFirstByOrderByFechaMsDesc().map(RepositoriosOro::cotizacion);
            }
        };
    }

    @Bean
    PuertosOro.TarifaCompraRepositorio tarifaCompraRepositorio(TarifaCompraJpa jpa) {
        return new PuertosOro.TarifaCompraRepositorio() {
            public void guardar(TarifaCompra t) {
                TarifaCompraEntidad e = new TarifaCompraEntidad();
                e.id = t.id().toString();
                e.leyId = t.leyId().toString();
                e.exactoCentavos = t.precioGramo().exacto().centavos();
                e.precioCentavos = t.precioGramo().redondeado().centavos();
                e.vigenteDesdeMs = t.vigenteDesde().toEpochMilli();
                e.fuente = t.fuente();
                e.responsableId = texto(t.responsable());
                e.cotizacionId = texto(t.cotizacionId());
                e.margenCentesimas = t.margen() == null ? null : centesimas(t.margen());
                jpa.save(e);
            }

            public Optional<TarifaCompra> vigente(UUID leyId) {
                return jpa.findFirstByLeyIdOrderByVigenteDesdeMsDescIdDesc(leyId.toString()).map(RepositoriosOro::tarifa);
            }

            public List<TarifaCompra> historial(UUID leyId, int limite) {
                return jpa.findByLeyIdOrderByVigenteDesdeMsDescIdDesc(leyId.toString(), PageRequest.of(0, limite))
                        .stream().map(RepositoriosOro::tarifa).toList();
            }

            public boolean existe(UUID id) {
                return jpa.existsById(id.toString());
            }
        };
    }

    @Bean
    PuertosOro.ConfiguracionRepositorio configuracionRepositorio(ConfiguracionJpa jpa) {
        return new PuertosOro.ConfiguracionRepositorio() {
            public Optional<Configuracion> obtener() {
                return jpa.findById(ID_CONFIGURACION).map(RepositoriosOro::configuracion);
            }

            public void guardar(Configuracion c) {
                ConfiguracionEntidad e = jpa.findById(ID_CONFIGURACION).orElseGet(ConfiguracionEntidad::new);
                e.id = ID_CONFIGURACION;
                e.redondeoTarifaModo = c.redondeoTarifa().modo().name();
                e.redondeoTarifaCentavos = c.redondeoTarifa().multiplo().centavos();
                e.redondeoTotalModo = c.redondeoTotal().modo().name();
                e.redondeoTotalCentavos = c.redondeoTotal().multiplo().centavos();
                e.margenCompraCentesimas = centesimas(c.margenCompra());
                e.antiguedadMaximaMin = Math.toIntExact(c.antiguedadMaxima().toMinutes());
                e.ajusteMaximoCentesimas = centesimas(c.ajusteMaximo());
                e.mermaToleradaCentesimas = centesimas(c.mermaToleradaFundicion());
                e.empresaNombre = c.empresa().nombre();
                e.empresaNit = c.empresa().nit();
                e.empresaDireccion = c.empresa().direccion();
                e.empresaTelefono = c.empresa().telefono();
                e.actualizadoMs = c.actualizado().toEpochMilli();
                jpa.save(e);
            }
        };
    }

    // ---------- Conversión ----------

    static Ley ley(LeyEntidad e) {
        return new Ley(UUID.fromString(e.id), e.codigo, e.nombre, new Pureza(e.purezaMilesimas), e.activa, e.orden);
    }

    static CotizacionReferencia cotizacion(CotizacionEntidad e) {
        return new CotizacionReferencia(UUID.fromString(e.id), Dinero.desdeCentavos(e.gramoFinoCentavos),
                e.usdOnzaMil == null ? null : BigDecimal.valueOf(e.usdOnzaMil, 3),
                e.trmMil == null ? null : BigDecimal.valueOf(e.trmMil, 3), e.fuente, Instant.ofEpochMilli(e.fechaMs),
                uuid(e.responsableId));
    }

    static TarifaCompra tarifa(TarifaCompraEntidad e) {
        return new TarifaCompra(UUID.fromString(e.id), UUID.fromString(e.leyId),
                new Precio(Dinero.desdeCentavos(e.exactoCentavos), Dinero.desdeCentavos(e.precioCentavos)),
                Instant.ofEpochMilli(e.vigenteDesdeMs), e.fuente, uuid(e.responsableId), uuid(e.cotizacionId),
                e.margenCentesimas == null ? null : BigDecimal.valueOf(e.margenCentesimas, 2));
    }

    static Configuracion configuracion(ConfiguracionEntidad e) {
        return new Configuracion(
                new Redondeo(Redondeo.Modo.valueOf(e.redondeoTarifaModo), Dinero.desdeCentavos(e.redondeoTarifaCentavos)),
                new Redondeo(Redondeo.Modo.valueOf(e.redondeoTotalModo), Dinero.desdeCentavos(e.redondeoTotalCentavos)),
                BigDecimal.valueOf(e.margenCompraCentesimas, 2), Duration.ofMinutes(e.antiguedadMaximaMin),
                BigDecimal.valueOf(e.ajusteMaximoCentesimas, 2), BigDecimal.valueOf(e.mermaToleradaCentesimas, 2),
                new Configuracion.DatosEmpresa(e.empresaNombre, e.empresaNit, e.empresaDireccion, e.empresaTelefono),
                Instant.ofEpochMilli(e.actualizadoMs));
    }

    static int centesimas(BigDecimal porcentaje) {
        return porcentaje.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).intValueExact();
    }

    static long milesimas(BigDecimal valor) {
        return valor.movePointRight(3).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
    }

    static String texto(UUID id) {
        return id == null ? null : id.toString();
    }

    static UUID uuid(String texto) {
        return texto == null ? null : UUID.fromString(texto);
    }
}
