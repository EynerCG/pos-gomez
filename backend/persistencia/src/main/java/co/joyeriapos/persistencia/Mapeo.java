package co.joyeriapos.persistencia;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.inventario.EstadoPieza;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.metales.Tarifa;
import co.joyeriapos.dominio.ventas.EstadoVenta;
import co.joyeriapos.dominio.ventas.Venta;

import java.time.Instant;
import java.util.UUID;

/** Convierte entre objetos del dominio y entidades JPA. El dominio nunca ve las entidades. */
final class Mapeo {

    private Mapeo() {
    }

    static Pieza aDominio(PiezaEntidad e) {
        return Pieza.reconstituir(UUID.fromString(e.id), e.codigoBarras, e.descripcion, MetalBase.valueOf(e.metal),
                new Pureza(e.purezaMilesimas), Gramos.desdeMiligramos(e.pesoMg),
                Dinero.desdeCentavos(e.manoObraCentavos), EstadoPieza.valueOf(e.estado));
    }

    static void copiar(Pieza p, PiezaEntidad e) {
        e.id = p.id().toString();
        e.codigoBarras = p.codigoBarras();
        e.descripcion = p.descripcion();
        e.metal = p.metal().name();
        e.purezaMilesimas = p.pureza().milesimas();
        e.pesoMg = p.peso().miligramos();
        e.manoObraCentavos = p.manoObra().centavos();
        e.estado = p.estado().name();
        e.actualizadoMs = System.currentTimeMillis();
    }

    static Tarifa aDominio(TarifaEntidad e) {
        return new Tarifa(UUID.fromString(e.id), MetalBase.valueOf(e.metal), Dinero.desdeCentavos(e.ventaCentavos),
                Dinero.desdeCentavos(e.compraCentavos), Instant.ofEpochMilli(e.vigenteDesdeMs));
    }

    static void copiar(Tarifa t, TarifaEntidad e) {
        e.id = t.id().toString();
        e.metal = t.metal().name();
        e.ventaCentavos = t.ventaGramoPuro().centavos();
        e.compraCentavos = t.compraGramoPuro().centavos();
        e.vigenteDesdeMs = t.vigenteDesde().toEpochMilli();
    }

    static Venta aDominio(VentaEntidad e) {
        return new Venta(UUID.fromString(e.id), UUID.fromString(e.claveIdempotencia), UUID.fromString(e.piezaId),
                Dinero.desdeCentavos(e.precioCentavos), Instant.ofEpochMilli(e.fechaMs), EstadoVenta.valueOf(e.estado));
    }

    static void copiar(Venta v, VentaEntidad e) {
        e.id = v.id().toString();
        e.claveIdempotencia = v.claveIdempotencia().toString();
        e.piezaId = v.piezaId().toString();
        e.precioCentavos = v.precio().centavos();
        e.fechaMs = v.fecha().toEpochMilli();
        e.estado = v.estado().name();
    }
}
