package tn.esprit.orderservice.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Enveloppe commune obligatoire pour tous les événements MS3.
 *
 * @param <T> type du payload métier
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventEnvelope<T> {

    /** UUID v4 unique de cet événement. */
    private String eventId;

    /** Type d'événement : OrderConfirmed, PaymentCompleted, etc. */
    private String eventType;

    /** Date/heure de création de l'événement. */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime occurredAt;

    /** Version du contrat (incrémenter si changement breaking). */
    @Builder.Default
    private String version = "1.0";

    /** Payload métier spécifique à chaque type d'événement. */
    private T payload;
}
