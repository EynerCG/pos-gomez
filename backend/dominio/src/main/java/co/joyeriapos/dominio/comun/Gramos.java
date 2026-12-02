package co.joyeriapos.dominio.comun;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Peso en gramos con precisión de miligramo (3 decimales). */
public record Gramos(BigDecimal valor) {

    public Gramos {
        Objects.requireNonNull(valor, "valor");
        if (valor.signum() <= 0) {
            throw new ReglaNegocioException("El peso debe ser mayor a 0 gramos");
        }
        valor = valor.setScale(3, RoundingMode.HALF_UP);
    }

    public static Gramos de(String valor) {
        return new Gramos(new BigDecimal(valor));
    }

    public static Gramos desdeMiligramos(long miligramos) {
        return new Gramos(BigDecimal.valueOf(miligramos, 3));
    }

    public long miligramos() {
        return valor.movePointRight(3).longValueExact();
    }
}
