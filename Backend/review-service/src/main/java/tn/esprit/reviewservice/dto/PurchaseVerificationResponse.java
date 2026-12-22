package tn.esprit.reviewservice.dto;

/**
 * Réponse de MS3 (order-service) à GET /orders/verify.
 * Même forme que PurchaseVerificationResponse côté MS3 :
 *   {"hasPurchased": true, "orderId": 12, "sellerId": "seller-1"}
 *   {"hasPurchased": false}
 */
public record PurchaseVerificationResponse(Boolean hasPurchased, Long orderId, String sellerId) {
}
