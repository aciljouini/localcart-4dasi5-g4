package tn.esprit.customorderservice.enums;

/**
 * Statut d'un devis
 */
public enum QuoteStatus {
    /**
     * Devis en attente de réponse du client
     */
    PENDING,
    
    /**
     * Devis accepté par le client
     */
    ACCEPTED,
    
    /**
     * Devis rejeté par le client
     */
    REJECTED,
    
    /**
     * Devis expiré (date de validité dépassée)
     */
    EXPIRED
}
