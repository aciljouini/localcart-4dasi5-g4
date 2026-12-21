package tn.esprit.orderservice.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Paiement d'une commande.
 * Relation 1:1 avec Order.
 */
@Entity
@Table(name = "payments", indexes = {
        @Index(name = "idx_payment_order", columnList = "order_id", unique = true),
        @Index(name = "idx_payment_customer", columnList = "customer_id"),
        @Index(name = "idx_payment_transaction_ref", columnList = "transaction_ref", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Commande associée (relation bidirectionnelle 1:1).
     */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false, unique = true, foreignKey = @ForeignKey(name = "fk_payment_order"))
    private Order order;

    /**
     * Identifiant du client (dénormalisé pour requêtes rapides).
     */
    @Column(name = "customer_id", nullable = false, length = 50)
    private String customerId;

    /**
     * Montant du paiement (copié depuis Order.totalAmount au moment du paiement).
     */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    /**
     * Méthode de paiement : CREDIT_CARD, PAYPAL, TEST_CARD, etc.
     */
    @Column(nullable = false, length = 50)
    private String method;

    /**
     * Statut du paiement.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PaymentStatus status = PaymentStatus.PENDING;

    /**
     * Référence de transaction unique (UUID) pour idempotence.
     * Généré au moment de la création du paiement.
     */
    @Column(name = "transaction_ref", nullable = false, unique = true, length = 100)
    private String transactionRef;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * Date de complétion du paiement (passage à COMPLETED).
     */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /**
     * Date d'échec du paiement (passage à FAILED).
     */
    @Column(name = "failed_at")
    private LocalDateTime failedAt;

    /**
     * Raison de l'échec (si FAILED).
     */
    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    /**
     * Date de remboursement (passage à REFUNDED).
     */
    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    /**
     * Raison du remboursement (si REFUNDED).
     */
    @Column(name = "refund_reason", length = 500)
    private String refundReason;
}
