package co.joyeriapos.dominio.inventario;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.metales.MetalBase;

import java.util.Objects;
import java.util.UUID;

/** Una joya única del inventario. Cada pieza física existe una sola vez. */
public final class Pieza {

    private final UUID id;
    private final String codigoBarras;
    private final String descripcion;
    private final MetalBase metal;
    private final Pureza pureza;
    private final Gramos peso;
    private final Dinero manoObra;
    private EstadoPieza estado;

    private Pieza(UUID id, String codigoBarras, String descripcion, MetalBase metal, Pureza pureza,
                  Gramos peso, Dinero manoObra, EstadoPieza estado) {
        this.id = Objects.requireNonNull(id, "id");
        if (codigoBarras == null || codigoBarras.isBlank()) {
            throw new ReglaNegocioException("La pieza necesita un código de barras");
        }
        if (descripcion == null || descripcion.isBlank()) {
            throw new ReglaNegocioException("La pieza necesita una descripción");
        }
        this.codigoBarras = codigoBarras.trim();
        this.descripcion = descripcion.trim();
        this.metal = Objects.requireNonNull(metal, "metal");
        this.pureza = Objects.requireNonNull(pureza, "pureza");
        this.peso = Objects.requireNonNull(peso, "peso");
        this.manoObra = Objects.requireNonNull(manoObra, "manoObra");
        this.estado = Objects.requireNonNull(estado, "estado");
    }

    public static Pieza nueva(UUID id, String codigoBarras, String descripcion, MetalBase metal,
                              Pureza pureza, Gramos peso, Dinero manoObra) {
        return new Pieza(id, codigoBarras, descripcion, metal, pureza, peso, manoObra, EstadoPieza.DISPONIBLE);
    }

    /** Reconstruye una pieza guardada (base de datos o sincronización). */
    public static Pieza reconstituir(UUID id, String codigoBarras, String descripcion, MetalBase metal,
                                     Pureza pureza, Gramos peso, Dinero manoObra, EstadoPieza estado) {
        return new Pieza(id, codigoBarras, descripcion, metal, pureza, peso, manoObra, estado);
    }

    public void verificarDisponible() {
        if (estado != EstadoPieza.DISPONIBLE) {
            throw new ReglaNegocioException("La pieza " + codigoBarras + " no está disponible (" + estado + ")");
        }
    }

    public void marcarVendida() {
        verificarDisponible();
        estado = EstadoPieza.VENDIDA;
    }

    public boolean estaDisponible() {
        return estado == EstadoPieza.DISPONIBLE;
    }

    public UUID id() { return id; }
    public String codigoBarras() { return codigoBarras; }
    public String descripcion() { return descripcion; }
    public MetalBase metal() { return metal; }
    public Pureza pureza() { return pureza; }
    public Gramos peso() { return peso; }
    public Dinero manoObra() { return manoObra; }
    public EstadoPieza estado() { return estado; }
}
