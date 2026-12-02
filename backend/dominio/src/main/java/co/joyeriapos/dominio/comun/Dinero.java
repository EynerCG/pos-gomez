package co.joyeriapos.dominio.comun;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Valor monetario en pesos colombianos (COP), siempre con 2 decimales.
 * Nunca se usa double para dinero.
 */
public record Dinero(BigDecimal valor) {

    public static final Dinero CERO = new Dinero(BigDecimal.ZERO);

    public Dinero {
        Objects.requireNonNull(valor, "valor");
        if (valor.signum() < 0) {
            throw new ReglaNegocioException("Un valor en dinero no puede ser negativo");
        }
        valor = valor.setScale(2, RoundingMode.HALF_UP);
    }

    public static Dinero cop(String valor) {
        return new Dinero(new BigDecimal(valor));
    }

    public static Dinero cop(BigDecimal valor) {
        return new Dinero(valor);
    }

    public static Dinero desdeCentavos(long centavos) {
        return new Dinero(BigDecimal.valueOf(centavos, 2));
    }

    public Dinero mas(Dinero otro) {
        return new Dinero(valor.add(otro.valor));
    }

    public Dinero por(BigDecimal factor) {
        return new Dinero(valor.multiply(factor));
    }

    /** Regla única de redondeo del negocio: al peso, mitad hacia arriba. */
    public Dinero redondearAlPeso() {
        return new Dinero(valor.setScale(0, RoundingMode.HALF_UP));
    }

    public boolean esMayorQue(Dinero otro) {
        return valor.compareTo(otro.valor) > 0;
    }

    public long centavos() {
        return valor.movePointRight(2).longValueExact();
    }
}
