package co.posgomez.domain.security;

/** The resource belongs to another branch. Translated to 404 (not 403) so its existence is not revealed. */
public class OutOfScopeException extends RuntimeException {
    public OutOfScopeException() {
        super("No encontrado");
    }
}
