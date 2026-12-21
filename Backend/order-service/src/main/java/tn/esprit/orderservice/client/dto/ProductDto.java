package tn.esprit.orderservice.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO représentant un produit retourné par MS2 Catalogue.
 * @JsonIgnoreProperties : champs supplémentaires de MS2 ignorés silencieusement.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductDto {
    private String id;
    private String name;
    private String sellerId;
    private BigDecimal price;
    private Integer stockQuantity;
    private Boolean active;
}
