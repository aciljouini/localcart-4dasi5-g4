package tn.esprit.orderservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Requête pour traiter un paiement.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRequest {

    @NotBlank(message = "La méthode de paiement est obligatoire")
    private String method; // "CREDIT_CARD", "PAYPAL", "TEST_CARD"

    /**
     * Numéro de carte (optionnel, utilisé pour simulation).
     * Cartes de test :
     * - 4111111111111111 → SUCCESS
     * - 4000000000000002 → DECLINE (FAILED)
     */
    private String cardNumber;
}
