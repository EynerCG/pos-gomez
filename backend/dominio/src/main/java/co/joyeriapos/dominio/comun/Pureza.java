package co.joyeriapos.dominio.comun;

import java.math.BigDecimal;

/**
 * Ley del metal en milésimas: 999 = oro 24K, 750 = 18K, 585 = 14K, 925 = plata 925.
 */
public record Pureza(int milesimas) {

    public Pureza {
        if (milesimas < 1 || milesimas > 1000) {
            throw new ReglaNegocioException("La pureza debe estar entre 1 y 1000 milésimas");
        }
    }

    /** Fracción de metal puro: 750 milésimas = 0.750. */
    public BigDecimal factor() {
        return BigDecimal.valueOf(milesimas, 3);
    }
}
