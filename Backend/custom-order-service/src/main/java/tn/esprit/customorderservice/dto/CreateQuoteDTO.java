package tn.esprit.customorderservice.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO pour créer un devis
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateQuoteDTO {
    
    @NotNull(message = "Le prix est obligatoire")
    @DecimalMin(value = "0.0", inclusive = false, message = "Le prix doit être positif")
    private BigDecimal price;
    
    @NotNull(message = "Le délai de livraison est obligatoire")
    @Min(value = 1, message = "Le délai de livraison doit être d'au moins 1 jour")
    private Integer deliveryDays;
    
    @Size(max = 2000, message = "Le message ne doit pas dépasser 2000 caractères")
    private String message;
    
    @NotNull(message = "La date de validité est obligatoire")
    @Future(message = "La date de validité doit être dans le futur")
    private LocalDate validUntil;
}
