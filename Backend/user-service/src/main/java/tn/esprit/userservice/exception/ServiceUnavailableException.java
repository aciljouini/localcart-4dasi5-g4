package tn.esprit.userservice.exception;

/**
 * Signals an unreachable upstream dependency (Keycloak existence check);
 * mapped to HTTP 503 by the global exception handler (Requirements 12.4, 14.1).
 */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String service) {
        super(service + " is unavailable");
    }
}
