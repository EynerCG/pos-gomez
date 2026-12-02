package co.joyeriapos.local.sync;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** Solo existe en la caja: la pantalla muestra si hay ventas sin subir y cuándo sincronizó. */
@RestController
@RequestMapping("/api/sync")
class EstadoSincronizacionController {

    private final Sincronizador sincronizador;
    private final EstadoSincronizacion estado;

    EstadoSincronizacionController(Sincronizador sincronizador, EstadoSincronizacion estado) {
        this.sincronizador = sincronizador;
        this.estado = estado;
    }

    @GetMapping("/estado")
    Estado estado() {
        return new Estado(true, sincronizador.pendientes(), estado.ultimaExitosa(), estado.ultimoError());
    }

    @PostMapping("/ahora")
    Estado sincronizarAhora() {
        sincronizador.sincronizar();
        return estado();
    }

    record Estado(boolean modoLocal, long ventasPendientes, Instant ultimaSincronizacion, String ultimoError) {
    }
}
