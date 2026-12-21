package tn.esprit.orderservice.exception;

/**
 * Hiérarchie d'exceptions pour les erreurs du catalogue MS2.
 *
 * ProductNotFoundException  → 404 MS3  (produit inconnu)
 * InsufficientStockException → 409 MS3 (stock insuffisant)
 * CatalogUnavailableException → 503 MS3 (MS2 en panne)
 */
public class CatalogServiceException extends RuntimeException {

    public CatalogServiceException(String message) {
        super(message);
    }

    /** Produit introuvable ou désactivé dans MS2 (HTTP 404). */
    public static class ProductNotFoundException extends CatalogServiceException {
        public ProductNotFoundException(String message) {
            super(message);
        }
    }

    /** Stock insuffisant dans MS2 (HTTP 409). */
    public static class InsufficientStockException extends CatalogServiceException {
        public InsufficientStockException(String message) {
            super(message);
        }
    }

    /** MS2 indisponible ou erreur inattendue (5xx, timeout, circuit ouvert). */
    public static class CatalogUnavailableException extends CatalogServiceException {
        public CatalogUnavailableException(String message) {
            super(message);
        }
    }
}
