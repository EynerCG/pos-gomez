package co.posgomez.local.station;

import com.sun.jna.platform.win32.Crypt32Util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.Optional;

/**
 * Keeps the station identity and secret (the ones the cloud gives when registering it) in a file of the data
 * folder, encrypted with Windows data protection (DPAPI, the same protection the Windows credential manager uses):
 * only the Windows user that saved it, on this PC, can read it. Copying the file to another PC is useless.
 * <p>
 * Outside Windows (development and CI) there is no DPAPI: the file is stored readable only by its owner.
 */
public class CredentialStore {

    /** How the secret is protected on disk. */
    public interface Protector {
        /** Short name shown on the station screen. */
        String name();

        byte[] protect(byte[] data);

        byte[] unprotect(byte[] data);
    }

    /** Windows data protection, bound to the current Windows user. */
    public static final class WindowsDataProtection implements Protector {
        public String name() {
            return "DPAPI";
        }

        public byte[] protect(byte[] data) {
            return Crypt32Util.cryptProtectData(data);
        }

        public byte[] unprotect(byte[] data) {
            return Crypt32Util.cryptUnprotectData(data);
        }
    }

    /** Only for development outside Windows: the file permissions are the protection. */
    public static final class OwnerOnlyFile implements Protector {
        public String name() {
            return "FILE";
        }

        public byte[] protect(byte[] data) {
            return data.clone();
        }

        public byte[] unprotect(byte[] data) {
            return data.clone();
        }
    }

    public static Protector forThisSystem() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows")
                ? new WindowsDataProtection() : new OwnerOnlyFile();
    }

    private final Path file;
    private final Protector protector;

    public CredentialStore(Path file, Protector protector) {
        this.file = file;
        this.protector = protector;
    }

    public String protection() {
        return protector.name();
    }

    public Optional<StationCredentials> load() {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            byte[] plain = protector.unprotect(Files.readAllBytes(file));
            String text = new String(plain, StandardCharsets.UTF_8);
            Arrays.fill(plain, (byte) 0);
            int newline = text.indexOf('\n');
            if (newline < 0) {
                throw new IllegalStateException("El archivo de credenciales de la caja está dañado: " + file);
            }
            return Optional.of(new StationCredentials(text.substring(0, newline), text.substring(newline + 1)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Writes to a temporary file and then replaces, so a power cut never leaves half a file. */
    public void save(StationCredentials credentials) {
        byte[] plain = (credentials.stationId() + "\n" + credentials.secret()).getBytes(StandardCharsets.UTF_8);
        try {
            byte[] protectedBytes = protector.protect(plain);
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(temp, protectedBytes);
            restrictToOwner(temp);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            Arrays.fill(plain, (byte) 0);
        }
    }

    private static void restrictToOwner(Path path) throws IOException {
        if (path.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"));
        }
    }
}
