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
 * Panier d'un client.
 * Un client ne peut avoir qu'un seul panier actif.
 */
@Entity
@Table(name = "carts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_cart_customer", columnNames = "customer_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Identifiant du client (provient de MS1 Utilisateurs).
     * Pas de clé étrangère vers MS1, uniquement l'ID.
     */
    @Column(name = "customer_id", nullable = false, unique = true, length = 50)
    private String customerId;

    /**
     * Articles dans le panier.
     * Relation bidirectionnelle : cascade ALL, orphanRemoval activé.
     */
    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CartItem> items = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ========== Méthodes utilitaires ==========

    /**
     * Ajoute un article au panier.
     * Si le même produit existe déjà, la quantité est mise à jour.
     */
    public void addItem(CartItem item) {
        // Vérifier si le produit existe déjà
        CartItem existingItem = items.stream()
                .filter(i -> i.getProductId().equals(item.getProductId()))
                .findFirst()
                .orElse(null);

        if (existingItem != null) {
            // Mise à jour de la quantité
            existingItem.setQuantity(existingItem.getQuantity() + item.getQuantity());
            existingItem.setUnitPrice(item.getUnitPrice()); // MAJ du prix si changé
        } else {
            // Ajout d'un nouvel article
            items.add(item);
            item.setCart(this);
        }
    }

    /**
     * Retire un article du panier.
     */
    public void removeItem(CartItem item) {
        items.remove(item);
        item.setCart(null);
    }

    /**
     * Vide le panier.
     */
    public void clear() {
        items.clear();
    }

    /**
     * Calcule le montant total du panier.
     */
    public BigDecimal getTotalAmount() {
        return items.stream()
                .map(CartItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Retourne le nombre total d'articles (somme des quantités).
     */
    public int getTotalItems() {
        return items.stream()
                .mapToInt(CartItem::getQuantity)
                .sum();
    }
}
