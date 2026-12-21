package tn.esprit.customorderservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.customorderservice.enums.RequestStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO pour les demandes personnalisées
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestDTO {
    private Long id;
    private String customerId;
    private String title;
    private String description;
    private BigDecimal budget;
    private LocalDate desiredDate;
    private RequestStatus status;
    private Long acceptedQuoteId;
    private Long orderId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<RequestAttachmentDTO> attachments;
    private Integer quotesCount;
}
