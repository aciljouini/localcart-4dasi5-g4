package tn.esprit.orderservice.service;

import tn.esprit.orderservice.dto.request.PaymentRequest;
import tn.esprit.orderservice.dto.response.PaymentResponse;

/**
 * Service de gestion des paiements.
 */
public interface PaymentService {

    /**
     * Traite le paiement d'une commande.
     * Idempotent : si un paiement COMPLETED existe déjà, le retourne sans retraiter.
     * Si un paiement FAILED existe, autorise un retry.
     * Atomique : Payment.status=COMPLETED et Order.status=CONFIRMED dans la même transaction.
     *
     * @param orderId identifiant de la commande
     * @param request détails du paiement (méthode, carte)
     * @param userId utilisateur courant, qui doit être le client de la commande
     * @return le paiement traité
     * @throws tn.esprit.orderservice.exception.ForbiddenException si la commande est à un autre client
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si commande introuvable
     * @throws tn.esprit.orderservice.exception.BusinessException si commande pas en PENDING_PAYMENT
     */
    PaymentResponse processPayment(Long orderId, PaymentRequest request, String userId);

    /**
     * Récupère le paiement d'une commande (client, vendeur de la commande ou ADMIN).
     *
     * @param orderId identifiant de la commande
     * @param userId utilisateur courant
     * @param userRoles rôles de l'utilisateur courant
     * @return le paiement
     * @throws tn.esprit.orderservice.exception.ForbiddenException si l'utilisateur n'a pas accès à la commande
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si paiement introuvable
     */
    PaymentResponse getPaymentByOrderId(Long orderId, String userId, String userRoles);

    /**
     * Rembourse un paiement à la demande d'un vendeur de la commande ou d'un ADMIN.
     *
     * @throws tn.esprit.orderservice.exception.ForbiddenException si l'utilisateur n'est pas vendeur de la commande
     * @see #refundPayment(Long, String)
     */
    void refundPayment(Long orderId, String reason, String userId, String userRoles);

    /**
     * Rembourse un paiement (si COMPLETED). Usage interne : aucun contrôle d'accès.
     * Change Payment.status à REFUNDED.
     *
     * @param orderId identifiant de la commande
     * @param reason raison du remboursement
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si paiement introuvable
     * @throws tn.esprit.orderservice.exception.BusinessException si paiement pas COMPLETED
     */
    void refundPayment(Long orderId, String reason);
}
