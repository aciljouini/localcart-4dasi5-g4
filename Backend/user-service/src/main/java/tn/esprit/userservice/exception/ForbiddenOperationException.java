package tn.esprit.userservice.exception;

/**
 * Signals an authenticated actor who is not allowed to perform the operation
 * (visibility or ownership denial); mapped to HTTP 403 (Requirement 14.1).
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
