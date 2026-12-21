package tn.esprit.customorderservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO pour les pièces jointes
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestAttachmentDTO {
    private Long id;
    private String fileUrl;
    private String fileName;
    private LocalDateTime uploadedAt;
}
