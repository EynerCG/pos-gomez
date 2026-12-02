package co.joyeriapos.aplicacion.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Secretos aleatorios largos (tokens de renovación, secreto de cada caja). Como tienen 256 bits de azar,
 * basta guardarlos con SHA-256; Argon2 se reserva para las contraseñas, que las escogen personas.
 */
public final class Secretos {

    private static final SecureRandom AZAR = new SecureRandom();

    private Secretos() {
    }

    public static String nuevo() {
        byte[] bytes = new byte[32];
        AZAR.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String hash(String secreto) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secreto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Compara en tiempo constante para no filtrar información por cuánto tarda. */
    public static boolean iguales(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
