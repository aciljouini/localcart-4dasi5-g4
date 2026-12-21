package tn.esprit.customorderservice.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.customorderservice.enums.QuoteStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant un devis soumis par un artisan/vendeur pour une demande
 */
@Entity
@Table(name = "quotes")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Quote {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    /**
     * Demande associée à ce devis
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    private Request request;
    
    /**
     * Identifiant Keycloak de l'artisan qui propose le devis
     */
    @Column(nullable = false)
    private String artisanId;
    
    /**
     * Prix proposé par l'artisan
     */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;
    
    /**
     * Nombre de jours nécessaires pour réaliser la commande
     */
    @Column(nullable = false)
    private Integer deliveryDays;
    
    /**
     * Message accompagnant le devis
     */
    @Column(columnDefinition = "TEXT")
    private String message;
    
    /**
     * Date de validité du devis
     */
    @Column(nullable = false)
    private LocalDate validUntil;
    
    /**
     * Statut du devis
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuoteStatus status = QuoteStatus.PENDING;
    
    /**
     * Date de création du devis
     */
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    /**
     * Messages de négociation entre le client et l'artisan
     */
    @OneToMany(mappedBy = "quote", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<QuoteMessage> messages = new ArrayList<>();
    
    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
