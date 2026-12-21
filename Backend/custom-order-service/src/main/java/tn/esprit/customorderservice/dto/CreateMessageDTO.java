package tn.esprit.customorderservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO pour créer un message de négociation
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateMessageDTO {
    
    @NotBlank(message = "Le contenu du message est obligatoire")
    private String content;
}
