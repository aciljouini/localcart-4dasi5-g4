package tn.esprit.orderservice.service.payment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Résultat d'un traitement de paiement.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentResult {

    /**
     * Succès ou échec du paiement.
     */
    private boolean success;

    /**
     * Raison de l'échec (si success = false).
     */
    private String failureReason;

    /**
     * Référence de transaction retournée par la passerelle.
     */
    private String transactionReference;

    public static PaymentResult success(String transactionRef) {
        return PaymentResult.builder()
                .success(true)
                .transactionReference(transactionRef)
                .build();
    }

    public static PaymentResult failure(String reason) {
        return PaymentResult.builder()
                .success(false)
                .failureReason(reason)
                .build();
    }
}
