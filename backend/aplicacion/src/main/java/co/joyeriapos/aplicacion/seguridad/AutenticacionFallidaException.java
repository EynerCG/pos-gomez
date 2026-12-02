package co.joyeriapos.aplicacion.seguridad;

/**
 * Credenciales inválidas, usuario inactivo o bloqueado, token vencido o caja revocada.
 * Los adaptadores REST la traducen a 401 con un mensaje genérico.
 */
public class AutenticacionFallidaException extends RuntimeException {
    public AutenticacionFallidaException(String mensaje) {
        super(mensaje);
    }
}
