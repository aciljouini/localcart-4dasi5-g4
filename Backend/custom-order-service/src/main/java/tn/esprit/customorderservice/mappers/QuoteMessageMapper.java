package tn.esprit.customorderservice.mappers;

import org.springframework.stereotype.Component;
import tn.esprit.customorderservice.dto.QuoteMessageDTO;
import tn.esprit.customorderservice.entities.QuoteMessage;

/**
 * Mapper pour convertir entre QuoteMessage et QuoteMessageDTO
 */
@Component
public class QuoteMessageMapper {
    
    public QuoteMessageDTO toDTO(QuoteMessage message) {
        if (message == null) return null;
        
        QuoteMessageDTO dto = new QuoteMessageDTO();
        dto.setId(message.getId());
        dto.setQuoteId(message.getQuote() != null ? message.getQuote().getId() : null);
        dto.setSenderId(message.getSenderId());
        dto.setSenderType(message.getSenderType());
        dto.setContent(message.getContent());
        dto.setSentAt(message.getSentAt());
        
        return dto;
    }
}
