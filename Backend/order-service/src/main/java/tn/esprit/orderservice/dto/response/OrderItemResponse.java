package tn.esprit.orderservice.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Réponse pour un article d'une commande.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItemResponse {

    private Long id;
    private String productId;
    private String sellerId;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
}
