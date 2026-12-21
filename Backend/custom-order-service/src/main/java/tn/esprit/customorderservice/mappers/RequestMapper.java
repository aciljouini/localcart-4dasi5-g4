package tn.esprit.customorderservice.mappers;

import org.springframework.stereotype.Component;
import tn.esprit.customorderservice.dto.RequestDTO;
import tn.esprit.customorderservice.entities.Request;

import java.util.stream.Collectors;

/**
 * Mapper pour convertir entre Request et RequestDTO
 */
@Component
public class RequestMapper {
    
    private final RequestAttachmentMapper attachmentMapper;
    
    public RequestMapper(RequestAttachmentMapper attachmentMapper) {
        this.attachmentMapper = attachmentMapper;
    }
    
    public RequestDTO toDTO(Request request) {
        if (request == null) return null;
        
        RequestDTO dto = new RequestDTO();
        dto.setId(request.getId());
        dto.setCustomerId(request.getCustomerId());
        dto.setTitle(request.getTitle());
        dto.setDescription(request.getDescription());
        dto.setBudget(request.getBudget());
        dto.setDesiredDate(request.getDesiredDate());
        dto.setStatus(request.getStatus());
        dto.setAcceptedQuoteId(request.getAcceptedQuoteId());
        dto.setOrderId(request.getOrderId());
        dto.setCreatedAt(request.getCreatedAt());
        dto.setUpdatedAt(request.getUpdatedAt());
        
        if (request.getAttachments() != null) {
            dto.setAttachments(
                request.getAttachments().stream()
                    .map(attachmentMapper::toDTO)
                    .collect(Collectors.toList())
            );
        }
        
        if (request.getQuotes() != null) {
            dto.setQuotesCount(request.getQuotes().size());
        }
        
        return dto;
    }
}
