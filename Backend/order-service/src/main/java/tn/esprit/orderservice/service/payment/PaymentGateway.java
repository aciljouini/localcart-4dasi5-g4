package tn.esprit.orderservice.service.payment;

import java.math.BigDecimal;

/**
 * Interface pour l'intégration avec une passerelle de paiement.
 * Permet de remplacer facilement l'implémentation (simulation → Stripe/PayPal/etc).
 */
public interface PaymentGateway {

    /**
     * Traite un paiement.
     *
     * @param amount montant à payer
     * @param method méthode de paiement (CREDIT_CARD, PAYPAL, etc.)
     * @param cardNumber numéro de carte (optionnel, pour simulation)
     * @return résultat du paiement
     */
    PaymentResult processPayment(BigDecimal amount, String method, String cardNumber);
}
