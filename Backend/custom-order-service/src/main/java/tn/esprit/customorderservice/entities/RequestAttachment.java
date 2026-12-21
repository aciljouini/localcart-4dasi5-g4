package tn.esprit.customorderservice.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Entité représentant une pièce jointe (photo, document) attachée à une demande
 */
@Entity
@Table(name = "request_attachments")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestAttachment {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    /**
     * Demande associée à cette pièce jointe
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    private Request request;
    
    /**
     * URL du fichier stocké (sur un service de stockage externe ou local)
     */
    @Column(nullable = false, length = 500)
    private String fileUrl;
    
    /**
     * Nom original du fichier
     */
    @Column(nullable = false, length = 255)
    private String fileName;
    
    /**
     * Date d'upload
     */
    @Column(nullable = false, updatable = false)
    private LocalDateTime uploadedAt;
    
    @PrePersist
    protected void onCreate() {
        this.uploadedAt = LocalDateTime.now();
    }
}
