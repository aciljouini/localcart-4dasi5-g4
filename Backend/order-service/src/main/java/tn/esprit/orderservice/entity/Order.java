package tn.esprit.orderservice.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Commande passée par un client.
 * Une commande peut contenir des produits de plusieurs vendeurs.
 * Pour simplifier la gestion, une commande = un ensemble d'articles pour un seul vendeur.
 * Si le panier contient des produits de plusieurs vendeurs, le service crée plusieurs commandes.
 */
@Entity
@Table(name = "orders", indexes = {
        @Index(name = "idx_order_customer", columnList = "customer_id"),
        @Index(name = "idx_order_status", columnList = "status"),
        @Index(name = "idx_order_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Identifiant du client (provient de MS1).
     */
    @Column(name = "customer_id", nullable = false, length = 50)
    private String customerId;

    /**
     * Adresse de livraison complète (récupérée depuis MS1 au moment du passage en caisse).
     * Stockée en texte pour conserver l'adresse même si elle est modifiée/supprimée dans MS1.
     */
    @Column(name = "delivery_address", nullable = false, length = 500)
    private String deliveryAddress;

    /**
     * Montant total de la commande (calculé à partir des items).
     */
    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    /**
     * Statut de la commande.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private OrderStatus status = OrderStatus.CREATED;

    /**
     * Articles de la commande.
     * Relation bidirectionnelle : cascade ALL, orphanRemoval activé.
     */
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();

    /**
     * Paiement de la commande (relation 1:1 bidirectionnelle).
     * Optionnel : une commande peut ne pas encore avoir de paiement.
     */
    @OneToOne(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Payment payment;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Date de confirmation du paiement (passage à CONFIRMED).
     */
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    /**
     * Date d'expédition (passage à SHIPPED).
     */
    @Column(name = "shipped_at")
    private LocalDateTime shippedAt;

    /**
     * Date de livraison (passage à DELIVERED).
     */
    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    /**
     * Date d'annulation (passage à CANCELLED).
     */
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    /**
     * Raison de l'annulation (optionnel).
     */
    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    // ========== Méthodes utilitaires ==========

    /**
     * Ajoute un article à la commande.
     */
    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    /**
     * Retire un article de la commande.
     */
    public void removeItem(OrderItem item) {
        items.remove(item);
        item.setOrder(null);
    }

    /**
     * Calcule le montant total de la commande à partir des items.
     */
    public BigDecimal calculateTotalAmount() {
        return items.stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Met à jour le montant total (à appeler après modification des items).
     */
    public void updateTotalAmount() {
        this.totalAmount = calculateTotalAmount();
    }

    /**
     * Vérifie si la commande peut être annulée (uniquement si CREATED, PENDING_PAYMENT ou CONFIRMED).
     */
    public boolean canBeCancelled() {
        return status == OrderStatus.CREATED
                || status == OrderStatus.PENDING_PAYMENT
                || status == OrderStatus.CONFIRMED;
    }

    /**
     * Vérifie si le vendeur peut mettre à jour le statut (seulement si CONFIRMED).
     */
    public boolean canBeShipped() {
        return status == OrderStatus.CONFIRMED;
    }

    /**
     * Retourne tous les IDs de vendeurs distincts dans cette commande.
     */
    public List<String> getSellerIds() {
        return items.stream()
                .map(OrderItem::getSellerId)
                .distinct()
                .toList();
    }
}
