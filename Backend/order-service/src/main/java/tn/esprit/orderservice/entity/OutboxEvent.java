package tn.esprit.orderservice.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Table Outbox : chaque ligne représente un événement à publier vers RabbitMQ.
 *
 * Cycle de vie :
 *  1. Écrite dans la MÊME transaction que le changement métier (statut PENDING).
 *  2. Le scheduler OutboxPublisher lit les lignes PENDING, publie sur RabbitMQ,
 *     puis marque la ligne PUBLISHED ou FAILED.
 *  3. Après MAX_RETRIES échecs consécutifs, la ligne passe à DEAD pour inspection manuelle.
 */
@Entity
@Table(name = "outbox_events", indexes = {
        @Index(name = "idx_outbox_status", columnList = "status"),
        @Index(name = "idx_outbox_created", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutboxEvent {

    public static final int MAX_RETRIES = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** UUID v4 unique de cet événement (utilisé comme eventId dans l'enveloppe). */
    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    /** Type d'événement : OrderConfirmed, OrderShipped, etc. */
    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    /** Routing key RabbitMQ : order.confirmed, order.shipped, etc. */
    @Column(name = "routing_key", nullable = false, length = 100)
    private String routingKey;

    /** Payload JSON complet (enveloppe + payload métier). */
    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private OutboxStatus status = OutboxStatus.PENDING;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    public enum OutboxStatus {
        PENDING, PUBLISHED, FAILED, DEAD
    }
}
