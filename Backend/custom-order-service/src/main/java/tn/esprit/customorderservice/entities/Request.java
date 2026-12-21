package tn.esprit.customorderservice.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.customorderservice.enums.RequestStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant une demande personnalisée publiée par un client
 */
@Entity
@Table(name = "requests")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Request {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    /**
     * Identifiant Keycloak du client qui a créé la demande
     */
    @Column(nullable = false)
    private String customerId;
    
    /**
     * Titre de la demande
     */
    @Column(nullable = false, length = 200)
    private String title;
    
    /**
     * Description détaillée de la demande
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;
    
    /**
     * Budget estimé du client
     */
    @Column(precision = 10, scale = 2)
    private BigDecimal budget;
    
    /**
     * Date de livraison souhaitée
     */
    private LocalDate desiredDate;
    
    /**
     * Statut de la demande
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.OPEN;
    
    /**
     * ID du devis accepté (null si aucun devis accepté)
     */
    private Long acceptedQuoteId;
    
    /**
     * ID de la commande créée dans MS3 après acceptation du devis
     */
    private Long orderId;
    
    /**
     * Date de création de la demande
     */
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    /**
     * Date de dernière mise à jour
     */
    private LocalDateTime updatedAt;
    
    /**
     * Pièces jointes de la demande (photos, documents de référence)
     */
    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RequestAttachment> attachments = new ArrayList<>();
    
    /**
     * Devis reçus pour cette demande
     */
    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Quote> quotes = new ArrayList<>();
    
    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
