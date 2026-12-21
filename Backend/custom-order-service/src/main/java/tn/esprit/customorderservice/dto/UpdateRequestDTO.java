package tn.esprit.customorderservice.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO pour mettre à jour une demande
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRequestDTO {
    
    @Size(max = 200, message = "Le titre ne doit pas dépasser 200 caractères")
    private String title;
    
    private String description;
    
    @DecimalMin(value = "0.0", inclusive = false, message = "Le budget doit être positif")
    private BigDecimal budget;
    
    @Future(message = "La date souhaitée doit être dans le futur")
    private LocalDate desiredDate;
}
