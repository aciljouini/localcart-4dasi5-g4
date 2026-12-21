package tn.esprit.orderservice.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Corps de la requête POST /products/{id}/stock/check vers MS2.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockCheckRequest {
    private Integer quantity;
}
