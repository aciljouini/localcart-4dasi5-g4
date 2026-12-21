package tn.esprit.customorderservice.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.customorderservice.enums.MessageSenderType;

import java.time.LocalDateTime;

/**
 * Entité représentant un message de négociation entre client et artisan
 */
@Entity
@Table(name = "quote_messages")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuoteMessage {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    /**
     * Devis associé à ce message
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quote_id", nullable = false)
    private Quote quote;
    
    /**
     * Identifiant Keycloak de l'expéditeur
     */
    @Column(nullable = false)
    private String senderId;
    
    /**
     * Type d'expéditeur (client ou vendeur)
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MessageSenderType senderType;
    
    /**
     * Contenu du message
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;
    
    /**
     * Date d'envoi du message
     */
    @Column(nullable = false, updatable = false)
    private LocalDateTime sentAt;
    
    @PrePersist
    protected void onCreate() {
        this.sentAt = LocalDateTime.now();
    }
}
