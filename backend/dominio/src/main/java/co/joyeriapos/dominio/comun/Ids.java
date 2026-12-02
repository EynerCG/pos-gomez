package co.joyeriapos.dominio.comun;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Genera identificadores UUID v7 (ordenados por tiempo). Cada dispositivo los crea
 * sin consultar al servidor, así dos cajas sin conexión nunca chocan.
 */
public final class Ids {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Ids() {
    }

    public static UUID nuevo() {
        long milisegundos = System.currentTimeMillis();
        long masSignificativos = (milisegundos << 16) | 0x7000L | (ALEATORIO.nextInt() & 0x0FFFL);
        long menosSignificativos = (ALEATORIO.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(masSignificativos, menosSignificativos);
    }
}
