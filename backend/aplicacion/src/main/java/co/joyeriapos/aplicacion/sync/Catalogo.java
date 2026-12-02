package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.inventario.EstadoPieza;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.metales.Tarifa;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Lo que la nube le envía a una caja: tarifas vigentes y piezas. */
public record Catalogo(List<TarifaDatos> tarifas, List<PiezaDatos> piezas) {

    public record TarifaDatos(UUID id, MetalBase metal, BigDecimal ventaGramoPuro, BigDecimal compraGramoPuro,
                              Instant vigenteDesde) {

        public static TarifaDatos de(Tarifa t) {
            return new TarifaDatos(t.id(), t.metal(), t.ventaGramoPuro().valor(), t.compraGramoPuro().valor(),
                    t.vigenteDesde());
        }

        public Tarifa aDominio() {
            return new Tarifa(id, metal, Dinero.cop(ventaGramoPuro), Dinero.cop(compraGramoPuro), vigenteDesde);
        }
    }

    public record PiezaDatos(UUID id, String codigoBarras, String descripcion, MetalBase metal, int purezaMilesimas,
                             BigDecimal pesoGramos, BigDecimal manoObra, EstadoPieza estado) {

        public static PiezaDatos de(Pieza p) {
            return new PiezaDatos(p.id(), p.codigoBarras(), p.descripcion(), p.metal(), p.pureza().milesimas(),
                    p.peso().valor(), p.manoObra().valor(), p.estado());
        }

        public Pieza aDominio() {
            return Pieza.reconstituir(id, codigoBarras, descripcion, metal, new Pureza(purezaMilesimas),
                    new Gramos(pesoGramos), Dinero.cop(manoObra), estado);
        }
    }
}
