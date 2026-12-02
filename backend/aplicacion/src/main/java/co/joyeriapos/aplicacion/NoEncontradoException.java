package co.joyeriapos.aplicacion;

/** El recurso pedido no existe. Los adaptadores REST lo traducen a 404. */
public class NoEncontradoException extends RuntimeException {
    public NoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
