package co.joyeriapos.aplicacion.sync;

import java.util.UUID;

public record ResultadoSincronizacion(UUID claveIdempotencia, Resultado resultado, String detalle) {

    public enum Resultado {
        /** Se registró en la nube. */
        ACEPTADA,
        /** Ya había llegado antes (reintento): no se duplica. */
        DUPLICADA,
        /** La pieza ya estaba vendida por otra caja: se guarda para revisión. */
        CONFLICTO,
        /** No se pudo registrar (por ejemplo, la pieza no existe en la nube). */
        RECHAZADA;

        public boolean procesada() {
            return this != RECHAZADA;
        }
    }
}
