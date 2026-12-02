package co.joyeriapos.local.sync;

import org.springframework.stereotype.Component;

import java.time.Instant;

/** Estado en memoria de la última sincronización, para mostrarlo en la caja. */
@Component
class EstadoSincronizacion {

    private volatile Instant ultimaExitosa;
    private volatile String ultimoError;

    void exito() {
        ultimaExitosa = Instant.now();
        ultimoError = null;
    }

    void fallo(String mensaje) {
        ultimoError = mensaje;
    }

    Instant ultimaExitosa() {
        return ultimaExitosa;
    }

    String ultimoError() {
        return ultimoError;
    }
}
