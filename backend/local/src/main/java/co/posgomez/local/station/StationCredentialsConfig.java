package co.posgomez.local.station;

import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Where the station gets its cloud credentials. The installer passes them once in POS_STATION_ID and
 * POS_STATION_SECRET; on startup they are moved to the protected {@link CredentialStore} and from then on the
 * environment variables can (and should) be removed. The owner can replace them later from the station.
 */
@Configuration
public class StationCredentialsConfig {

    private static final Logger log = LoggerFactory.getLogger(StationCredentialsConfig.class);

    /** File in the data folder with the encrypted credentials. */
    static final String FILE_NAME = "station-credentials.dat";

    /** Current credentials; empty until the station is configured. */
    public static final class Current {
        private final AtomicReference<StationCredentials> value = new AtomicReference<>();
        private final CredentialStore store;

        Current(CredentialStore store, StationCredentials initial) {
            this.store = store;
            value.set(initial);
        }

        public Optional<StationCredentials> get() {
            return Optional.ofNullable(value.get());
        }

        public String protection() {
            return store.protection();
        }

        void replace(StationCredentials credentials) {
            store.save(credentials);
            value.set(credentials);
        }
    }

    @Bean
    CredentialStore credentialStore(@Value("${pos.data}") String dataFolder) {
        return new CredentialStore(Path.of(dataFolder).resolve(FILE_NAME), CredentialStore.forThisSystem());
    }

    @Bean
    Current stationCredentials(CredentialStore store, @Value("${pos.station.id:}") String stationId,
                               @Value("${pos.station.secret:}") String secret) {
        if (!stationId.isBlank() && !secret.isBlank()) {
            StationCredentials given = new StationCredentials(stationId, secret);
            if (!store.load().map(given::equals).orElse(false)) {
                store.save(given);
                log.info("Credenciales de la caja guardadas con protección {}. Ya puedes quitar POS_STATION_SECRET"
                        + " de las variables de entorno.", store.protection());
            }
            return new Current(store, given);
        }
        StationCredentials saved = store.load().orElse(null);
        if (saved == null) {
            log.warn("La caja no tiene credenciales de la nube: no sincronizará hasta configurarlas");
        }
        return new Current(store, saved);
    }

    /** Only on the station (listens on 127.0.0.1). The secret is never returned. */
    @RestController
    @RequestMapping("/api/station/credentials")
    static class CredentialsController {

        private final Current current;

        CredentialsController(Current current) {
            this.current = current;
        }

        @GetMapping
        Status status(Scope who) {
            who.require(Permission.MANAGE_SYSTEM);
            return new Status(current.get().map(StationCredentials::stationId).orElse(null), current.get().isPresent(),
                    current.protection());
        }

        /** The owner replaces the credentials, for example after registering the station again in the cloud. */
        @PutMapping
        Status replace(Scope who, @Valid @RequestBody NewCredentials body) {
            who.require(Permission.MANAGE_SYSTEM);
            current.replace(new StationCredentials(body.stationId(), body.secret()));
            return status(who);
        }

        record NewCredentials(@NotBlank String stationId, @NotBlank String secret) {
        }

        /** @param protection DPAPI on Windows */
        record Status(String stationId, boolean configured, String protection) {
        }
    }
}
