package co.joyeriapos.aplicacion.oro;

import co.joyeriapos.aplicacion.Falsos;
import co.joyeriapos.aplicacion.NoEncontradoException;
import co.joyeriapos.aplicacion.seguridad.Auditor;
import co.joyeriapos.aplicacion.sync.TarifasCaja;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.oro.Configuracion;
import co.joyeriapos.dominio.oro.CotizacionReferencia;
import co.joyeriapos.dominio.oro.Ley;
import co.joyeriapos.dominio.oro.Redondeo;
import co.joyeriapos.dominio.oro.TarifaCompra;
import co.joyeriapos.dominio.seguridad.AccesoDenegadoException;
import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServicioTarifasTest {

    final Falsos.Reloj reloj = new Falsos.Reloj();
    final Falsos.Leyes leyes = new Falsos.Leyes();
    final Falsos.Cotizaciones cotizaciones = new Falsos.Cotizaciones();
    final Falsos.TarifasCompra tarifas = new Falsos.TarifasCompra();
    final Falsos.Configuraciones configuraciones = new Falsos.Configuraciones();
    final Falsos.Auditoria auditoria = new Falsos.Auditoria();
    final Auditor auditor = new Auditor(auditoria, reloj);
    final ServicioConfiguracion configuracion = new ServicioConfiguracion(configuraciones, auditor, reloj);
    final ServicioTarifas servicio = new ServicioTarifas(leyes, cotizaciones, tarifas, configuracion, auditor, reloj);

    final Alcance dueno = new Alcance(Ids.nuevo(), Rol.DUENO, Optional.empty());
    final Alcance admin = new Alcance(Ids.nuevo(), Rol.ADMINISTRADOR, Optional.of(Ids.nuevo()));
    Ley ley24;
    Ley ley18;

    @BeforeEach
    void leyes() {
        ley24 = servicio.crearLey(dueno, "24k", "Oro 24 kilates", 999, 1);
        ley18 = servicio.crearLey(dueno, "18K", "Oro 18 kilates", 750, 4);
    }

    @Test
    void soloElDuenoAdministraLeyesYPrecios() {
        assertThat(ley24.codigo()).isEqualTo("24K");
        assertThatThrownBy(() -> servicio.crearLey(dueno, "18K", "Repetida", 750, 9)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> servicio.crearLey(admin, "14K", "X", 585, 5)).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.registrarCotizacionDirecta(admin, Dinero.cop("400000"), null))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.fijarManual(admin, ley18.id(), Dinero.cop("250000"), null))
                .isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> configuracion.actualizar(admin, configuracion.obtener()))
                .isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void previsualizarNoGuardaYAplicarSi() {
        CotizacionReferencia c = servicio.registrarCotizacionMercado(dueno, new BigDecimal("3615.5"),
                new BigDecimal("3437.49"), "Mercado");
        assertThat(servicio.ultimaCotizacion()).contains(c);

        List<TarifaCompra> vista = servicio.previsualizar(dueno, c.id(), BigDecimal.ZERO);
        assertThat(vista).hasSize(2);
        assertThat(servicio.vigentes()).allMatch(ServicioTarifas.TarifaVigente::vencida);

        servicio.aplicarAutocalculo(dueno, c.id(), null);
        assertThat(servicio.vigentes()).noneMatch(ServicioTarifas.TarifaVigente::vencida);
        // Margen 12 % por defecto y redondeo hacia abajo a $100: 18K = 263.721,06 → 263.700.
        TarifaCompra t18 = servicio.historial(ley18.id(), 5).getFirst();
        assertThat(t18.precioGramo().exacto()).isEqualTo(Dinero.cop("263721.06"));
        assertThat(t18.precio()).isEqualTo(Dinero.cop("263700"));
        assertThat(auditoria.datos).extracting(r -> r.accion()).contains("REGISTRAR_COTIZACION", "FIJAR_TARIFA");

        assertThatThrownBy(() -> servicio.previsualizar(dueno, c.id(), new BigDecimal("100")))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> servicio.previsualizar(dueno, Ids.nuevo(), null)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void laTarifaSeVenceConElTiempoYLaLeyInactivaNoSeLista() {
        servicio.fijarManual(dueno, ley18.id(), Dinero.cop("263720.82"), "Pizarra");
        assertThat(servicio.cotizar(ley18.id(), Gramos.de("1")).tarifaVencida()).isFalse();

        reloj.avanzar(Duration.ofHours(25));
        assertThat(servicio.cotizar(ley18.id(), Gramos.de("1")).tarifaVencida()).isTrue();
        assertThatThrownBy(() -> servicio.cotizar(ley24.id(), Gramos.de("1"))).isInstanceOf(ReglaNegocioException.class);

        servicio.actualizarLey(dueno, ley24.id(), "Oro 24", 999, false, 1);
        assertThat(servicio.vigentes()).extracting(v -> v.ley().codigo()).containsExactly("18K");
        assertThatThrownBy(() -> servicio.historial(Ids.nuevo(), 5)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void configuracionPorDefectoYCambios() {
        assertThat(configuracion.obtener().margenCompra()).isEqualByComparingTo("12");
        Configuracion base = configuracion.obtener();
        Configuracion nueva = new Configuracion(Redondeo.NINGUNO, new Redondeo(Redondeo.Modo.ARRIBA, Dinero.cop("1000")),
                new BigDecimal("10"), Duration.ofHours(8), base.ajusteMaximo(), base.mermaToleradaFundicion(),
                base.empresa(), reloj.instant());
        configuracion.actualizar(dueno, nueva);

        servicio.fijarManual(dueno, ley18.id(), Dinero.cop("263720.82"), null);
        ServicioTarifas.Cotizacion c = servicio.cotizar(ley18.id(), Gramos.de("4.37"));
        assertThat(c.tarifa().precio()).isEqualTo(Dinero.cop("263720.82"));
        assertThat(c.total().redondeado()).isEqualTo(Dinero.cop("1153000"));
        assertThat(auditoria.datos.getLast().accion()).isEqualTo("FIJAR_TARIFA");
    }

    @Test
    void laCajaRecibeTarifasSinDuplicarlas() {
        TarifaCompra t = servicio.fijarManual(dueno, ley18.id(), Dinero.cop("250000"), null);
        Falsos.TarifasCompra tarifasCaja = new Falsos.TarifasCompra();
        Falsos.Configuraciones confCaja = new Falsos.Configuraciones();
        TarifasCaja.Aplicar aplicar = new TarifasCaja.Aplicar(new Falsos.Leyes(), tarifasCaja,
                new ServicioConfiguracion(confCaja, auditor, reloj));
        TarifasCaja datos = new TarifasCaja(servicio.leyes(), List.of(t), configuracion.obtener());
        aplicar.ejecutar(datos);
        aplicar.ejecutar(datos);
        assertThat(tarifasCaja.historial(ley18.id(), 10)).hasSize(1);
        assertThat(confCaja.obtener()).isPresent();
    }
}
