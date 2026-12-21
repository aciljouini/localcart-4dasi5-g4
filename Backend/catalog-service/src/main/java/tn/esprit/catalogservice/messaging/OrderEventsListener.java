package tn.esprit.catalogservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tn.esprit.catalogservice.config.RabbitMQConfig;
import tn.esprit.catalogservice.event.EventEnvelope;
import tn.esprit.catalogservice.event.EventTypes;
import tn.esprit.catalogservice.event.OrderCancelledPayload;
import tn.esprit.catalogservice.event.OrderConfirmedPayload;
import tn.esprit.catalogservice.service.StockService;

@Component
public class OrderEventsListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventsListener.class);

    private final StockService stockService;
    private final ObjectMapper objectMapper;

    public OrderEventsListener(StockService stockService, ObjectMapper objectMapper) {
        this.stockService = stockService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitMQConfig.STOCK_QUEUE)
    public void onOrderEvent(EventEnvelope<JsonNode> event,
                             @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey) {
        String type = event.eventType() != null ? event.eventType() : routingKey;
        log.info("Événement reçu : {} ({})", type, event.eventId());
        switch (type) {
            case EventTypes.ORDER_CONFIRMED ->
                    stockService.onOrderConfirmed(objectMapper.treeToValue(event.payload(), OrderConfirmedPayload.class));
            case EventTypes.ORDER_CANCELLED ->
                    stockService.onOrderCancelled(objectMapper.treeToValue(event.payload(), OrderCancelledPayload.class));
            default -> throw new AmqpRejectAndDontRequeueException("Événement inattendu : " + type);
        }
    }
}