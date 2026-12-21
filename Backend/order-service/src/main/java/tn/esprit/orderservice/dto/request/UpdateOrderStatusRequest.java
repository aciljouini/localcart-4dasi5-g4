package tn.esprit.orderservice.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.orderservice.entity.OrderStatus;

/**
 * Requête pour mettre à jour le statut d'une commande (vendeur uniquement).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateOrderStatusRequest {

    @NotNull(message = "Le nouveau statut est obligatoire")
    private OrderStatus status;

    // Optionnel : raison si passage à CANCELLED
    private String reason;
}
