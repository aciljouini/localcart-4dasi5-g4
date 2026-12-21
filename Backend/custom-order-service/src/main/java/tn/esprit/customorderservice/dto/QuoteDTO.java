package tn.esprit.customorderservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.customorderservice.enums.QuoteStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO pour les devis
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuoteDTO {
    private Long id;
    private Long requestId;
    private String artisanId;
    private BigDecimal price;
    private Integer deliveryDays;
    private String message;
    private LocalDate validUntil;
    private QuoteStatus status;
    private LocalDateTime createdAt;
    private Integer messagesCount;
}
