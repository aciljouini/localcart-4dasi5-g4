package tn.esprit.orderservice.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.orderservice.config.RabbitMQConfig;
import tn.esprit.orderservice.entity.Order;
import tn.esprit.orderservice.entity.OutboxEvent;
import tn.esprit.orderservice.entity.Payment;
import tn.esprit.orderservice.event.payload.*;
import tn.esprit.orderservice.repository.OutboxEventRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implémentation de OrderEventPublisher.
 * Sérialise l'enveloppe + payload en JSON et persiste dans outbox_events.
 * S'exécute dans la transaction ouverte par le service appelant (pas de @Transactional ici).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxEventPublisher implements OrderEventPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper = buildMapper();

    // ── PaymentCompleted + OrderConfirmed ───────────────────────────────────

    @Override
    public void publishPaymentCompleted(Payment payment, Order order) {
        // 1. PaymentCompleted
        PaymentCompletedPayload paymentPayload = PaymentCompletedPayload.builder()
                .paymentId(payment.getId())
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .amount(payment.getAmount())
                .completedAt(payment.getCompletedAt())
                .build();
        save(RabbitMQConfig.RK_PAYMENT_COMPLETED, "PaymentCompleted", paymentPayload);

        // 2. OrderConfirmed (même transaction)
        List<OrderItemPayload> items = order.getItems().stream()
                .map(i -> OrderItemPayload.builder()
                        .productId(i.getProductId())
                        .sellerId(i.getSellerId())
                        .quantity(i.getQuantity())
                        .unitPrice(i.getUnitPrice())
                        .build())
                .collect(Collectors.toList());

        OrderConfirmedPayload orderPayload = OrderConfirmedPayload.builder()
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .orderType("STANDARD")
                .sellerIds(order.getSellerIds())
                .items(items)
                .totalAmount(order.getTotalAmount())
                .confirmedAt(order.getConfirmedAt())
                .build();
        save(RabbitMQConfig.RK_ORDER_CONFIRMED, "OrderConfirmed", orderPayload);
    }

    // ── PaymentFailed ────────────────────────────────────────────────────────

    @Override
    public void publishPaymentFailed(Payment payment, Order order) {
        PaymentFailedPayload payload = PaymentFailedPayload.builder()
                .paymentId(payment.getId())
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .reason(payment.getFailureReason())
                .failedAt(payment.getFailedAt())
                .build();
        save(RabbitMQConfig.RK_PAYMENT_FAILED, "PaymentFailed", payload);
    }

    // ── OrderShipped ─────────────────────────────────────────────────────────

    @Override
    public void publishOrderShipped(Order order) {
        // Prend le premier sellerId distinct (commandes STANDARD = même vendeur en général)
        String sellerId = order.getSellerIds().isEmpty() ? null : order.getSellerIds().get(0);

        OrderShippedPayload payload = OrderShippedPayload.builder()
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .sellerId(sellerId)
                .shippedAt(order.getShippedAt())
                .build();
        save(RabbitMQConfig.RK_ORDER_SHIPPED, "OrderShipped", payload);
    }

    // ── OrderCancelled ───────────────────────────────────────────────────────

    @Override
    public void publishOrderCancelled(Order order, String reason) {
        List<OrderCancelledPayload.CancelledItem> items = order.getItems().stream()
                .map(i -> OrderCancelledPayload.CancelledItem.builder()
                        .productId(i.getProductId())
                        .quantity(i.getQuantity())
                        .build())
                .collect(Collectors.toList());

        OrderCancelledPayload payload = OrderCancelledPayload.builder()
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .reason(reason)
                .cancelledAt(order.getCancelledAt())
                .items(items)
                .build();
        save(RabbitMQConfig.RK_ORDER_CANCELLED, "OrderCancelled", payload);
    }

    // ── Méthode utilitaire ───────────────────────────────────────────────────

    private <T> void save(String routingKey, String eventType, T payloadObj) {
        String eventId = UUID.randomUUID().toString();

        EventEnvelope<T> envelope = EventEnvelope.<T>builder()
                .eventId(eventId)
                .eventType(eventType)
                .occurredAt(LocalDateTime.now())
                .version("1.0")
                .payload(payloadObj)
                .build();

        String json;
        try {
            json = objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize event " + eventType, e);
        }

        OutboxEvent outbox = OutboxEvent.builder()
                .eventId(eventId)
                .eventType(eventType)
                .routingKey(routingKey)
                .payload(json)
                .build();

        outboxEventRepository.save(outbox);
        log.debug("Outbox event saved: type={}, eventId={}", eventType, eventId);
    }

    private static ObjectMapper buildMapper() {
        ObjectMapper m = new ObjectMapper();
        m.registerModule(new JavaTimeModule());
        m.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return m;
    }
}
