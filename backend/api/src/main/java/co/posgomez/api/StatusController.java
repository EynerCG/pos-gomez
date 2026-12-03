package co.posgomez.api;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;

/**
 * Public answer at the root address, so opening the server in a browser says it is running instead of a
 * 401. It shows no data of the business; everything under /api still needs a session.
 */
@RestController
@Hidden
class StatusController {

    record Status(String service, String app, String status, String message, Instant time, String docs) {
    }

    private final String app;
    private final boolean docs;
    private final Clock clock;

    StatusController(@Value("${spring.application.name}") String app,
                     @Value("${springdoc.swagger-ui.enabled:true}") boolean docs, Clock clock) {
        this.app = app;
        this.docs = docs;
        this.clock = clock;
    }

    @GetMapping("/")
    Status status() {
        return new Status("POS Gómez", app, "UP", "Servidor en línea. La API está en /api y necesita iniciar sesión.",
                clock.instant(), docs ? "/swagger-ui.html" : null);
    }
}
