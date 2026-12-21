package tn.esprit.userservice.exception;

/**
 * Signals a duplicate state transition (already liked, already following);
 * mapped to HTTP 409 by the global exception handler (Requirement 14.1).
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
