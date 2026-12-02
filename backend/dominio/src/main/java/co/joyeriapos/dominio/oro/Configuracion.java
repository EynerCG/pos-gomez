package co.joyeriapos.dominio.oro;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Ajustes de la empresa que usan las tarifas y la compra. Solo la cambia el dueño.
 * Los parámetros de retroventa y de cumplimiento se agregan en sus hitos (5 y 8).
 *
 * @param redondeoTarifa       redondeo del precio por gramo de cada tarifa
 * @param redondeoTotal        redondeo del total que se paga en una compra
 * @param margenCompra         porcentaje que se descuenta del valor del oro al autocalcular tarifas (0 es válido)
 * @param antiguedadMaxima     edad máxima de la tarifa antes de pedir autorización para comprar
 * @param ajusteMaximo         porcentaje que el administrador puede subir o bajar el precio sin autorización
 * @param mermaToleradaFundicion porcentaje de merma aceptable al fundir
 */
public record Configuracion(Redondeo redondeoTarifa, Redondeo redondeoTotal, BigDecimal margenCompra,
                            Duration antiguedadMaxima, BigDecimal ajusteMaximo, BigDecimal mermaToleradaFundicion,
                            DatosEmpresa empresa, Instant actualizado) {

    public record DatosEmpresa(String nombre, String nit, String direccion, String telefono) {
        public DatosEmpresa {
            nombre = limpio(nombre);
            nit = limpio(nit);
            direccion = limpio(direccion);
            telefono = limpio(telefono);
        }

        private static String limpio(String s) {
            return s == null ? "" : s.strip();
        }
    }

    public Configuracion {
        Objects.requireNonNull(redondeoTarifa, "redondeoTarifa");
        Objects.requireNonNull(redondeoTotal, "redondeoTotal");
        Objects.requireNonNull(antiguedadMaxima, "antiguedadMaxima");
        Objects.requireNonNull(empresa, "empresa");
        Objects.requireNonNull(actualizado, "actualizado");
        porcentaje(margenCompra, "El margen de compra", false);
        porcentaje(ajusteMaximo, "El ajuste máximo", true);
        porcentaje(mermaToleradaFundicion, "La merma tolerada", true);
        if (antiguedadMaxima.isNegative() || antiguedadMaxima.isZero()) {
            throw new ReglaNegocioException("La antigüedad máxima de la tarifa debe ser mayor a 0");
        }
    }

    /** Valores con los que arranca una empresa nueva. */
    public static Configuracion porDefecto(Instant ahora) {
        Redondeo cien = new Redondeo(Redondeo.Modo.ABAJO, Dinero.cop("100"));
        return new Configuracion(cien, cien, new BigDecimal("12"), Duration.ofHours(24), new BigDecimal("3"),
                new BigDecimal("1.5"), new DatosEmpresa("", "", "", ""), ahora);
    }

    private static void porcentaje(BigDecimal valor, String nombre, boolean admiteCien) {
        if (valor == null || valor.signum() < 0 || valor.compareTo(BigDecimal.valueOf(100)) > 0
                || (!admiteCien && valor.compareTo(BigDecimal.valueOf(100)) == 0)) {
            throw new ReglaNegocioException(nombre + " debe estar entre 0 y " + (admiteCien ? "100" : "menos de 100") + " %");
        }
    }
}
