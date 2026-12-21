package tn.esprit.orderservice.event;

import tn.esprit.orderservice.entity.Order;
import tn.esprit.orderservice.entity.Payment;

/**
 * Interface technique isolant la publication d'événements.
 * L'implémentation écrit dans l'Outbox (même transaction que le changement métier).
 * Ne publie PAS directement sur RabbitMQ — c'est le rôle d'OutboxScheduler.
 */
public interface OrderEventPublisher {

    /** Paiement complété + commande confirmée (même transaction). */
    void publishPaymentCompleted(Payment payment, Order order);

    /** Paiement échoué. */
    void publishPaymentFailed(Payment payment, Order order);

    /** Commande expédiée. */
    void publishOrderShipped(Order order);

    /** Commande annulée (MS2 en a besoin pour remettre le stock). */
    void publishOrderCancelled(Order order, String reason);
}
