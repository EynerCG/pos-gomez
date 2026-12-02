package co.joyeriapos.dominio.seguridad;

/** El usuario no tiene el permiso pedido. Los adaptadores REST lo traducen a 403. */
public class AccesoDenegadoException extends RuntimeException {
    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
