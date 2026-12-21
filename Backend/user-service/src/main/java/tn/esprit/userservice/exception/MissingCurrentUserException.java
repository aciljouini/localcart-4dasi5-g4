package tn.esprit.userservice.exception;

/**
 * Thrown when the {@code X-User-Id} header is absent or blank on an endpoint
 * that acts as the current user; rendered as a 400 ProblemDetail with detail
 * "X-User-Id header is required" (Requirements 2.2, 14.1).
 */
public class MissingCurrentUserException extends BadRequestException {

    public MissingCurrentUserException(String headerName) {
        super(headerName + " header is required");
    }
}
