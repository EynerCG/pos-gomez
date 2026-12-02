package co.posgomez.domain.common;

/** Thrown when an operation breaks a business rule. The message is shown to the user (in Spanish). */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
