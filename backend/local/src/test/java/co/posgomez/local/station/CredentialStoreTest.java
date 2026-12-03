package co.posgomez.local.station;

import co.posgomez.domain.common.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class CredentialStoreTest {

    static final String ID = "01a23931-0000-7000-8000-000000000001";

    @TempDir
    Path folder;

    @Test
    void savesAndLoadsWithTheProtectionOfThisSystem() throws Exception {
        CredentialStore store = new CredentialStore(folder.resolve("c.dat"), CredentialStore.forThisSystem());
        assertThat(store.load()).isEmpty();
        store.save(new StationCredentials(ID, "secreto-largo-123"));
        assertThat(store.load()).contains(new StationCredentials(ID, "secreto-largo-123"));
        assertThat(Files.exists(folder.resolve("c.dat.tmp"))).isFalse();
        // Replacing keeps a single file.
        store.save(new StationCredentials(ID, "otro-secreto"));
        assertThat(store.load().orElseThrow().secret()).isEqualTo("otro-secreto");
    }

    @Test
    void onWindowsTheFileIsEncrypted() throws Exception {
        assumeTrue(System.getProperty("os.name", "").toLowerCase().startsWith("windows"));
        CredentialStore store = new CredentialStore(folder.resolve("c.dat"), new CredentialStore.WindowsDataProtection());
        store.save(new StationCredentials(ID, "secreto-largo-123"));
        String raw = new String(Files.readAllBytes(folder.resolve("c.dat")), StandardCharsets.ISO_8859_1);
        assertThat(raw).doesNotContain("secreto-largo-123").doesNotContain(ID);
        assertThat(store.protection()).isEqualTo("DPAPI");
        assertThat(store.load().orElseThrow().secret()).isEqualTo("secreto-largo-123");
    }

    @Test
    void plainFileForDevelopment() throws Exception {
        CredentialStore store = new CredentialStore(folder.resolve("c.dat"), new CredentialStore.OwnerOnlyFile());
        store.save(new StationCredentials(ID, "abc"));
        assertThat(store.protection()).isEqualTo("FILE");
        assertThat(store.load().orElseThrow().stationId()).isEqualTo(ID);
        Files.writeString(folder.resolve("c.dat"), "dañado");
        assertThatThrownBy(store::load).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void validatesTheCredentialsAndHidesTheSecret() {
        assertThat(new StationCredentials(ID, "abc").toString()).doesNotContain("abc").contains("***");
        assertThatThrownBy(() -> new StationCredentials("", "abc")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> new StationCredentials("no-es-uuid", "abc")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> new StationCredentials(ID, null)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> new StationCredentials(ID, "a\nb")).isInstanceOf(BusinessRuleException.class);
    }
}
