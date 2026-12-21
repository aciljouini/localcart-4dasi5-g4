package tn.esprit.orderservice.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Réponse pour GET /orders/verify (utilisé par MS6 Avis).
 * Les champs orderId et sellerId ne sont présents que si hasPurchased = true.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Résultat de la vérification d'achat pour MS6")
public class PurchaseVerificationResponse {

    @Schema(description = "true si le client a acheté ce produit dans une commande CONFIRMED/SHIPPED/DELIVERED")
    private boolean hasPurchased;

    @Schema(description = "ID de la commande concernée (null si hasPurchased = false)")
    private Long orderId;

    @Schema(description = "ID du vendeur du produit dans cette commande (null si hasPurchased = false)")
    private String sellerId;
}
