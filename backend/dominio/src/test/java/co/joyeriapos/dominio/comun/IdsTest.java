package co.joyeriapos.dominio.comun;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class IdsTest {

    @Test
    void generaUuidVersion7Unicos() {
        Set<UUID> vistos = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            UUID id = Ids.nuevo();
            assertThat(id.version()).isEqualTo(7);
            assertThat(id.variant()).isEqualTo(2);
            assertThat(vistos.add(id)).isTrue();
        }
    }
}
