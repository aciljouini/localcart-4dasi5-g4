package tn.esprit.orderservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Requête pour créer une commande à partir du panier.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateOrderRequest {

    @NotBlank(message = "L'ID du client est obligatoire")
    private String customerId;

    @NotBlank(message = "L'adresse de livraison est obligatoire")
    private String deliveryAddress;

    // Note: deliveryAddress fourni directement dans le body (pas récupéré depuis MS1)
}
