package tn.esprit.userservice.exception;

/**
 * Signals a missing resource (post, user, follow target); mapped to HTTP 404
 * by the global exception handler (Requirement 14.1).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(String resource, Object id) {
        super("Resource '" + resource + "' with id '" + id + "' not found");
    }
}
