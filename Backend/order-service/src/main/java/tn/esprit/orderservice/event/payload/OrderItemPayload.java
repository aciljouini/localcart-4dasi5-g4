package tn.esprit.orderservice.event.payload;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Article embarqué dans OrderConfirmed et OrderCancelled. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItemPayload {
    private String productId;   // nullable pour commandes CUSTOM (section 4)
    private String sellerId;
    private Integer quantity;
    private BigDecimal unitPrice;
}
