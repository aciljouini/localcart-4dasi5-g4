package tn.esprit.orderservice.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Article dans un panier.
 * Stocke uniquement les IDs des entités d'autres services (productId, sellerId).
 */
@Entity
@Table(name = "cart_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Panier auquel appartient cet article.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cart_item_cart"))
    private Cart cart;

    /**
     * Identifiant du produit (provient de MS2 Catalogue).
     * Pas de clé étrangère vers MS2.
     */
    @Column(name = "product_id", nullable = false, length = 50)
    private String productId;

    /**
     * Identifiant du vendeur (provient de MS2).
     * Nécessaire pour découper les commandes par vendeur.
     */
    @Column(name = "seller_id", nullable = false, length = 50)
    private String sellerId;

    /**
     * Quantité du produit.
     */
    @Column(nullable = false)
    private Integer quantity;

    /**
     * Prix unitaire au moment de l'ajout au panier.
     * Capturé depuis MS2 Catalogue.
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
        if (cart != null) {
            cart.getItems().remove(this);
        }
    }
}
