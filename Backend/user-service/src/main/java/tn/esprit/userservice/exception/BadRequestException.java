package tn.esprit.userservice.exception;

/**
 * Signals a malformed or semantically invalid request; mapped to HTTP 400
 * by the global exception handler (Requirement 14.1).
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException() {
        super("Bad request");
    }

    public BadRequestException(String message) {
        super(message);
    }
}
