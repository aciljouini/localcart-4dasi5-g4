package tn.esprit.customorderservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.customorderservice.entities.RequestAttachment;

import java.util.List;

/**
 * Repository pour gérer les pièces jointes des demandes
 */
@Repository
public interface RequestAttachmentRepository extends JpaRepository<RequestAttachment, Long> {
    
    /**
     * Trouver toutes les pièces jointes d'une demande
     */
    List<RequestAttachment> findByRequestId(Long requestId);
}
