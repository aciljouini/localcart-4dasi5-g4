package tn.esprit.customorderservice.exceptions;

/**
 * Exception levée en cas de mauvaise requête
 */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
