package tn.esprit.orderservice.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Article dans une commande.
 * Capturé depuis CartItem au moment du passage en caisse.
 */
@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Commande à laquelle appartient cet article.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_order_item_order"))
    private Order order;

    /**
     * Identifiant du produit (provient de MS2 Catalogue).
     */
    @Column(name = "product_id", nullable = false, length = 50)
    private String productId;

    /**
     * Identifiant du vendeur (provient de MS2).
     */
    @Column(name = "seller_id", nullable = false, length = 50)
    private String sellerId;

    /**
     * Quantité commandée.
     */
    @Column(nullable = false)
    private Integer quantity;

    /**
     * Prix unitaire au moment de la commande (capturé depuis MS2).
     * Figé pour garder l'historique même si le prix change dans le catalogue.
     */
    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    // ========== Méthodes utilitaires ==========

    /**
     * Calcule le sous-total de cet article (quantité × prix unitaire).
     */
    public BigDecimal getSubtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    @PreRemove
    private void preRemove() {
        if (order != null) {
            order.getItems().remove(this);
        }
    }
}
