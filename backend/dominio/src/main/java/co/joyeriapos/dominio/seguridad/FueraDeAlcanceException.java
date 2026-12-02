package co.joyeriapos.dominio.seguridad;

/**
 * El recurso pertenece a otra sede. Se traduce a 404 (no 403) para no revelar
 * que existe.
 */
public class FueraDeAlcanceException extends RuntimeException {
    public FueraDeAlcanceException() {
        super("No encontrado");
    }
}
