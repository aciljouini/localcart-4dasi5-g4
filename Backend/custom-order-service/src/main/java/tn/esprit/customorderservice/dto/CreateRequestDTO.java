package tn.esprit.customorderservice.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * DTO pour créer une nouvelle demande
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateRequestDTO {
    
    @NotBlank(message = "Le titre est obligatoire")
    @Size(max = 200, message = "Le titre ne doit pas dépasser 200 caractères")
    private String title;
    
    @NotBlank(message = "La description est obligatoire")
    private String description;
    
    @DecimalMin(value = "0.0", inclusive = false, message = "Le budget doit être positif")
    private BigDecimal budget;
    
    @Future(message = "La date souhaitée doit être dans le futur")
    private LocalDate desiredDate;
    
    private List<String> attachmentUrls;
}
