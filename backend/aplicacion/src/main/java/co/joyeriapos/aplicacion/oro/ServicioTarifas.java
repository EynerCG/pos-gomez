package co.joyeriapos.aplicacion.oro;

import co.joyeriapos.aplicacion.NoEncontradoException;
import co.joyeriapos.aplicacion.seguridad.Auditor;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.oro.CalculadoraTarifas;
import co.joyeriapos.dominio.oro.Configuracion;
import co.joyeriapos.dominio.oro.CotizacionReferencia;
import co.joyeriapos.dominio.oro.Ley;
import co.joyeriapos.dominio.oro.Precio;
import co.joyeriapos.dominio.oro.TarifaCompra;
import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Permiso;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Leyes, cotización de referencia y tarifas de compra. Solo el dueño fija precios; cualquiera
 * con sesión los consulta. La tarifa es de toda la empresa (igual en todas las sedes).
 */
public class ServicioTarifas {

    private final PuertosOro.LeyRepositorio leyes;
    private final PuertosOro.CotizacionRepositorio cotizaciones;
    private final PuertosOro.TarifaCompraRepositorio tarifas;
    private final ServicioConfiguracion configuracion;
    private final Auditor auditor;
    private final Clock reloj;

    public ServicioTarifas(PuertosOro.LeyRepositorio leyes, PuertosOro.CotizacionRepositorio cotizaciones,
                           PuertosOro.TarifaCompraRepositorio tarifas, ServicioConfiguracion configuracion,
                           Auditor auditor, Clock reloj) {
        this.leyes = leyes;
        this.cotizaciones = cotizaciones;
        this.tarifas = tarifas;
        this.configuracion = configuracion;
        this.auditor = auditor;
        this.reloj = reloj;
    }

    // ---------- Leyes ----------

    public List<Ley> leyes() {
        return leyes.todas();
    }

    public Ley crearLey(Alcance quien, String codigo, String nombre, int purezaMilesimas, int orden) {
        quien.exigir(Permiso.FIJAR_TARIFAS);
        Ley ley = Ley.nueva(codigo, nombre, new Pureza(purezaMilesimas), orden);
        if (leyes.porCodigo(ley.codigo()).isPresent()) {
            throw new ReglaNegocioException("Ya existe la ley " + ley.codigo());
        }
        leyes.guardar(ley);
        auditor.registrar(quien, null, "CREAR_LEY", "ley", ley.id(), ley.codigo() + " " + purezaMilesimas + "‰");
        return ley;
    }

    /** Cambiar la pureza no toca las tarifas vigentes: hay que recalcularlas. */
    public Ley actualizarLey(Alcance quien, UUID id, String nombre, int purezaMilesimas, boolean activa, int orden) {
        quien.exigir(Permiso.FIJAR_TARIFAS);
        Ley actual = ley(id);
        Ley nueva = actual.con(nombre, new Pureza(purezaMilesimas), activa, orden);
        leyes.guardar(nueva);
        auditor.registrar(quien, null, "ACTUALIZAR_LEY", "ley", id, actual.codigo() + ": pureza "
                + actual.pureza().milesimas() + "‰ → " + purezaMilesimas + "‰, activa " + activa);
        return nueva;
    }

    // ---------- Cotización de referencia ----------

    public CotizacionReferencia registrarCotizacionMercado(Alcance quien, BigDecimal usdOnza, BigDecimal trm,
                                                           String fuente) {
        quien.exigir(Permiso.FIJAR_TARIFAS);
        return guardarCotizacion(quien, CotizacionReferencia.desdeMercado(usdOnza, trm, fuente, reloj.instant(),
                quien.usuarioId()));
    }

    public CotizacionReferencia registrarCotizacionDirecta(Alcance quien, Dinero gramoFino, String fuente) {
        quien.exigir(Permiso.FIJAR_TARIFAS);
        return guardarCotizacion(quien, CotizacionReferencia.directa(gramoFino, fuente, reloj.instant(),
                quien.usuarioId()));
    }

    public Optional<CotizacionReferencia> ultimaCotizacion() {
        return cotizaciones.ultima();
    }

    private CotizacionReferencia guardarCotizacion(Alcance quien, CotizacionReferencia c) {
        cotizaciones.guardar(c);
        auditor.registrar(quien, null, "REGISTRAR_COTIZACION", "cotizacion", c.id(),
                "Gramo fino " + c.gramoFino().valor() + (c.usdOnza() == null ? "" : " (USD/oz " + c.usdOnza()
                        + ", TRM " + c.trm() + ")") + ", fuente " + c.fuente());
        return c;
    }

    // ---------- Tarifas ----------

    /**
     * Calcula las tarifas de todas las leyes activas desde una cotización, sin guardar nada.
     * Sirve para que el dueño revise antes de aplicar.
     *
     * @param margen nulo para usar el de la configuración
     */
    public List<TarifaCompra> previsualizar(Alcance quien, UUID cotizacionId, BigDecimal margen) {
        quien.exigir(Permiso.FIJAR_TARIFAS);
        CotizacionReferencia c = cotizaciones.porId(cotizacionId)
                .orElseThrow(() -> new NoEncontradoException("No existe la cotización " + cotizacionId));
        Configuracion conf = configuracion.obtener();
        BigDecimal m = margen == null ? conf.margenCompra() : margen;
        if (m.signum() < 0 || m.compareTo(BigDecimal.valueOf(100)) >= 0) {
            throw new ReglaNegocioException("El margen debe estar entre 0 y menos de 100 %");
        }
        Instant ahora = reloj.instant();
        return leyes.todas().stream().filter(Ley::activa)
                .map(ley -> CalculadoraTarifas.autocalcular(c, ley, m, conf.redondeoTarifa(), ahora, quien.usuarioId()))
                .toList();
    }

    /** Calcula y guarda las tarifas de todas las leyes activas: pasan a ser las vigentes. */
    public List<TarifaCompra> aplicarAutocalculo(Alcance quien, UUID cotizacionId, BigDecimal margen) {
        List<TarifaCompra> nuevas = previsualizar(quien, cotizacionId, margen);
        for (TarifaCompra t : nuevas) {
            guardarTarifa(quien, t, "Autocálculo margen " + t.margen() + "%");
        }
        return nuevas;
    }

    /** El dueño escribe el precio exacto de una ley; se aplica el redondeo de tarifa configurado. */
    public TarifaCompra fijarManual(Alcance quien, UUID leyId, Dinero precioExacto, String fuente) {
        quien.exigir(Permiso.FIJAR_TARIFAS);
        ley(leyId);
        TarifaCompra t = TarifaCompra.manual(leyId, precioExacto, configuracion.obtener().redondeoTarifa(), fuente,
                reloj.instant(), quien.usuarioId());
        guardarTarifa(quien, t, "Manual");
        return t;
    }

    private void guardarTarifa(Alcance quien, TarifaCompra t, String origen) {
        Optional<TarifaCompra> anterior = tarifas.vigente(t.leyId());
        tarifas.guardar(t);
        auditor.registrar(quien, null, "FIJAR_TARIFA", "tarifa_compra", t.id(), ley(t.leyId()).codigo() + ": "
                + anterior.map(a -> a.precio().valor().toPlainString()).orElse("sin tarifa") + " → "
                + t.precio().valor().toPlainString() + " (exacto " + t.precioGramo().exacto().valor() + "). " + origen);
    }

    /** Tarifa vigente de cada ley activa, con su antigüedad. */
    public List<TarifaVigente> vigentes() {
        Instant ahora = reloj.instant();
        Duration maxima = configuracion.obtener().antiguedadMaxima();
        return leyes.todas().stream().filter(Ley::activa)
                .map(ley -> {
                    Optional<TarifaCompra> t = tarifas.vigente(ley.id());
                    boolean vencida = t.isEmpty() || t.get().edad(ahora).compareTo(maxima) > 0;
                    return new TarifaVigente(ley, t.orElse(null), vencida);
                })
                .toList();
    }

    public List<TarifaCompra> historial(UUID leyId, int limite) {
        ley(leyId);
        return tarifas.historial(leyId, Math.clamp(limite, 1, 500));
    }

    /**
     * Simula el valor de una compra: precio del gramo vigente × gramos, con el redondeo del total.
     * Lanza error si la ley no tiene tarifa.
     */
    public Cotizacion cotizar(UUID leyId, Gramos gramos) {
        Ley ley = ley(leyId);
        TarifaCompra t = tarifas.vigente(leyId)
                .orElseThrow(() -> new ReglaNegocioException("La ley " + ley.codigo() + " no tiene tarifa"));
        Configuracion conf = configuracion.obtener();
        Precio total = CalculadoraTarifas.valorCompra(t, gramos, conf.redondeoTotal());
        boolean vencida = t.edad(reloj.instant()).compareTo(conf.antiguedadMaxima()) > 0;
        return new Cotizacion(ley, t, gramos, total, vencida);
    }

    private Ley ley(UUID id) {
        return leyes.porId(id).orElseThrow(() -> new NoEncontradoException("No existe la ley " + id));
    }

    /**
     * @param vencida sin tarifa, o con más antigüedad que la permitida: la compra pedirá autorización
     */
    public record TarifaVigente(Ley ley, TarifaCompra tarifa, boolean vencida) {
    }

    public record Cotizacion(Ley ley, TarifaCompra tarifa, Gramos gramos, Precio total, boolean tarifaVencida) {
    }
}
