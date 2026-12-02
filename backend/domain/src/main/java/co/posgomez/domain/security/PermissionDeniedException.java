package co.posgomez.domain.security;

/** The user lacks the requested permission. REST adapters translate it to 403. */
public class PermissionDeniedException extends RuntimeException {
    public PermissionDeniedException(String message) {
        super(message);
    }
}
