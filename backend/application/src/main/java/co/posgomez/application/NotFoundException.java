package co.posgomez.application;

/** The requested resource does not exist. REST adapters translate it to 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
