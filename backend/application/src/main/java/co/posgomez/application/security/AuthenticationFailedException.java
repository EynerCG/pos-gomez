package co.posgomez.application.security;

/**
 * Invalid credentials, inactive or locked user, expired token or revoked station.
 * REST adapters translate it to 401 with a generic message.
 */
public class AuthenticationFailedException extends RuntimeException {
    public AuthenticationFailedException(String message) {
        super(message);
    }
}
