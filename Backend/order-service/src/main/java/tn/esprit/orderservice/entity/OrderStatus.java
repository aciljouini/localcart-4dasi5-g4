package tn.esprit.orderservice.entity;

/**
 * Statut d'une commande dans son cycle de vie.
 * Transitions valides :
 * - CREATED → PENDING_PAYMENT (après création)
 * - PENDING_PAYMENT → CONFIRMED (paiement réussi)
 * - PENDING_PAYMENT → CANCELLED (paiement échoué ou annulation client)
 * - CONFIRMED → SHIPPED (vendeur expédie)
 * - SHIPPED → DELIVERED (livraison confirmée)
 * - CONFIRMED → CANCELLED (annulation exceptionnelle)
 */
public enum OrderStatus {
    /**
     * Commande créée, en attente de paiement.
     */
    CREATED,

    /**
     * En attente du résultat du paiement.
     */
    PENDING_PAYMENT,

    /**
     * Paiement confirmé, commande validée.
     */
    CONFIRMED,

    /**
     * Commande expédiée par le vendeur.
     */
    SHIPPED,

    /**
     * Commande livrée au client.
     */
    DELIVERED,

    /**
     * Commande annulée (paiement échoué, demande client, ou autre).
     */
    CANCELLED
}
