package tn.esprit.customorderservice.enums;

/**
 * Statut d'une demande personnalisée
 */
public enum RequestStatus {
    /**
     * Demande ouverte, en attente de devis
     */
    OPEN,
    
    /**
     * Au moins un devis a été soumis
     */
    QUOTED,
    
    /**
     * Un devis a été accepté par le client
     */
    ACCEPTED,
    
    /**
     * La commande est terminée
     */
    COMPLETED,
    
    /**
     * La demande a été annulée
     */
    CANCELLED,
    
    /**
     * La demande a expiré sans réponse
     */
    EXPIRED
}
