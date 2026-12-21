package tn.esprit.orderservice.service.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Implémentation simulée de la passerelle de paiement.
 * Utilise des règles déterministes pour simuler succès/échec.
 */
@Component
@Slf4j
public class SimulatedPaymentGateway implements PaymentGateway {

    // Cartes de test (Stripe test cards)
    private static final String SUCCESS_CARD = "4111111111111111"; // Visa success
    private static final String DECLINE_CARD = "4000000000000002"; // Card declined
    private static final String INSUFFICIENT_FUNDS_CARD = "4000000000009995"; // Insufficient funds

    @Override
    public PaymentResult processPayment(BigDecimal amount, String method, String cardNumber) {
        log.info("Processing payment: amount={}, method={}, cardNumber={}****", 
                amount, method, cardNumber != null ? cardNumber.substring(0, 4) : "N/A");

        // Simulation de latence réseau
        simulateDelay();

        // Règle 1 : Montant invalide
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("Payment failed: invalid amount {}", amount);
            return PaymentResult.failure("Montant invalide");
        }

        // Règle 2 : Montant trop faible (< 0.50 EUR)
        if (amount.compareTo(new BigDecimal("0.50")) < 0) {
            log.warn("Payment failed: amount too low {}", amount);
            return PaymentResult.failure("Montant minimum non atteint (0.50 EUR)");
        }

        // Règle 3 : Carte de test spécifique
        if (cardNumber != null) {
            if (cardNumber.equals(DECLINE_CARD)) {
                log.warn("Payment failed: card declined");
                return PaymentResult.failure("Carte refusée par la banque");
            }
            if (cardNumber.equals(INSUFFICIENT_FUNDS_CARD)) {
                log.warn("Payment failed: insufficient funds");
                return PaymentResult.failure("Fonds insuffisants");
            }
            if (cardNumber.equals(SUCCESS_CARD)) {
                String txRef = generateTransactionRef();
                log.info("Payment successful: txRef={}", txRef);
                return PaymentResult.success(txRef);
            }
        }

        // Règle 4 : Méthode de paiement TEST_CARD → toujours succès
        if ("TEST_CARD".equalsIgnoreCase(method)) {
            String txRef = generateTransactionRef();
            log.info("Payment successful (TEST_CARD): txRef={}", txRef);
            return PaymentResult.success(txRef);
        }

        // Règle 5 : Autres cas → succès par défaut (90% du temps en production réelle)
        String txRef = generateTransactionRef();
        log.info("Payment successful (default): txRef={}", txRef);
        return PaymentResult.success(txRef);
    }

    /**
     * Génère une référence de transaction unique.
     */
    private String generateTransactionRef() {
        return "TXN-" + UUID.randomUUID().toString().toUpperCase().substring(0, 8);
    }

    /**
     * Simule une latence réseau (100-300ms).
     */
    private void simulateDelay() {
        try {
            Thread.sleep(150);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
