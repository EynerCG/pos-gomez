package co.posgomez.local.station;

import co.posgomez.domain.common.Ids;
import co.posgomez.domain.security.PermissionDeniedException;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StationCredentialsConfigTest {

    static final String ID = "01a23931-0000-7000-8000-000000000001";
    static final String OTHER = "01a23931-0000-7000-8000-000000000002";

    @TempDir
    Path folder;

    final StationCredentialsConfig config = new StationCredentialsConfig();

    @Test
    void theEnvironmentIsSavedOnceAndThenNotNeeded() {
        CredentialStore store = config.credentialStore(folder.toString());
        assertThat(config.stationCredentials(store, "", "").get()).isEmpty();

        StationCredentialsConfig.Current first = config.stationCredentials(store, ID, "secreto");
        assertThat(first.get()).contains(new StationCredentials(ID, "secreto"));
        // Same values again: nothing changes.
        config.stationCredentials(store, ID, "secreto");

        // Next start without the environment variables: read from the protected file.
        StationCredentialsConfig.Current later = config.stationCredentials(store, "", "");
        assertThat(later.get()).contains(new StationCredentials(ID, "secreto"));
        assertThat(later.protection()).isIn("DPAPI", "FILE");
    }

    @Test
    void theOwnerReplacesThemWithoutSeeingTheSecret() {
        CredentialStore store = config.credentialStore(folder.toString());
        StationCredentialsConfig.Current current = config.stationCredentials(store, ID, "secreto");
        var controller = new StationCredentialsConfig.CredentialsController(current);
        Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());
        Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(Ids.next()));

        var status = controller.status(owner);
        assertThat(status.configured()).isTrue();
        assertThat(status.stationId()).isEqualTo(ID);
        assertThat(status.toString()).doesNotContain("secreto");

        controller.replace(owner, new StationCredentialsConfig.CredentialsController.NewCredentials(OTHER, "nuevo"));
        assertThat(store.load()).contains(new StationCredentials(OTHER, "nuevo"));
        assertThat(current.get().orElseThrow().stationId()).isEqualTo(OTHER);

        assertThatThrownBy(() -> controller.status(admin)).isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> controller.replace(admin,
                new StationCredentialsConfig.CredentialsController.NewCredentials(ID, "x")))
                .isInstanceOf(PermissionDeniedException.class);
    }
}
