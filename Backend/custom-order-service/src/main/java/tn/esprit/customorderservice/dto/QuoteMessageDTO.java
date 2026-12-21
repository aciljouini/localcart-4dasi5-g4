package tn.esprit.customorderservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.customorderservice.enums.MessageSenderType;

import java.time.LocalDateTime;

/**
 * DTO pour les messages de négociation
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuoteMessageDTO {
    private Long id;
    private Long quoteId;
    private String senderId;
    private MessageSenderType senderType;
    private String content;
    private LocalDateTime sentAt;
}
