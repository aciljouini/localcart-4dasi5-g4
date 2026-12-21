package tn.esprit.customorderservice.mappers;

import org.springframework.stereotype.Component;
import tn.esprit.customorderservice.dto.RequestAttachmentDTO;
import tn.esprit.customorderservice.entities.RequestAttachment;

/**
 * Mapper pour convertir entre RequestAttachment et RequestAttachmentDTO
 */
@Component
public class RequestAttachmentMapper {
    
    public RequestAttachmentDTO toDTO(RequestAttachment attachment) {
        if (attachment == null) return null;
        
        RequestAttachmentDTO dto = new RequestAttachmentDTO();
        dto.setId(attachment.getId());
        dto.setFileUrl(attachment.getFileUrl());
        dto.setFileName(attachment.getFileName());
        dto.setUploadedAt(attachment.getUploadedAt());
        
        return dto;
    }
}
