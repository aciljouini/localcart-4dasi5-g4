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
     * @return le paiement traité
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si commande introuvable
     * @throws tn.esprit.orderservice.exception.BusinessException si commande pas en PENDING_PAYMENT
     */
    PaymentResponse processPayment(Long orderId, PaymentRequest request);

    /**
     * Récupère le paiement d'une commande.
     *
     * @param orderId identifiant de la commande
     * @return le paiement
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si paiement introuvable
     */
    PaymentResponse getPaymentByOrderId(Long orderId);

    /**
     * Rembourse un paiement (si COMPLETED).
     * Change Payment.status à REFUNDED.
     *
     * @param orderId identifiant de la commande
     * @param reason raison du remboursement
     * @throws tn.esprit.orderservice.exception.ResourceNotFoundException si paiement introuvable
     * @throws tn.esprit.orderservice.exception.BusinessException si paiement pas COMPLETED
     */
    void refundPayment(Long orderId, String reason);
}
