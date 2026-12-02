package co.joyeriapos.aplicacion.inventario;

import co.joyeriapos.dominio.metales.MetalBase;

import java.math.BigDecimal;

public record NuevaPieza(String codigoBarras, String descripcion, MetalBase metal, int purezaMilesimas,
                         BigDecimal pesoGramos, BigDecimal manoObra) {
}
