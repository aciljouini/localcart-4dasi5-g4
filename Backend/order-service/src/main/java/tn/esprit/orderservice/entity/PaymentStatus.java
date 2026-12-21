package tn.esprit.orderservice.entity;

/**
 * Statut d'un paiement dans son cycle de vie.
 */
public enum PaymentStatus {
    /**
     * Paiement en attente de traitement.
     */
    PENDING,

    /**
     * Paiement complété avec succès.
     */
    COMPLETED,

    /**
     * Paiement échoué.
     */
    FAILED,

    /**
     * Paiement remboursé.
     */
    REFUNDED
}
