package tn.esprit.customorderservice.mappers;

import org.springframework.stereotype.Component;
import tn.esprit.customorderservice.dto.QuoteDTO;
import tn.esprit.customorderservice.entities.Quote;

/**
 * Mapper pour convertir entre Quote et QuoteDTO
 */
@Component
public class QuoteMapper {
    
    public QuoteDTO toDTO(Quote quote) {
        if (quote == null) return null;
        
        QuoteDTO dto = new QuoteDTO();
        dto.setId(quote.getId());
        dto.setRequestId(quote.getRequest() != null ? quote.getRequest().getId() : null);
        dto.setArtisanId(quote.getArtisanId());
        dto.setPrice(quote.getPrice());
        dto.setDeliveryDays(quote.getDeliveryDays());
        dto.setMessage(quote.getMessage());
        dto.setValidUntil(quote.getValidUntil());
        dto.setStatus(quote.getStatus());
        dto.setCreatedAt(quote.getCreatedAt());
        
        if (quote.getMessages() != null) {
            dto.setMessagesCount(quote.getMessages().size());
        }
        
        return dto;
    }
}
