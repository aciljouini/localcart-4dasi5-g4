package tn.esprit.catalogservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tn.esprit.catalogservice.config.RabbitMQConfig;
import tn.esprit.catalogservice.event.EventTypes;
import tn.esprit.catalogservice.event.OrderCancelledPayload;
import tn.esprit.catalogservice.event.OrderConfirmedPayload;
import tn.esprit.catalogservice.service.StockService;

/**
 * CONSOMMATEUR de MS3 Commandes, file catalogue.stock.update :
 *  - OrderConfirmed -> baisse le stock
 *  - OrderCancelled -> remet le stock
 *
 * On lit le JSON nous-mêmes, car MS3 envoie son JSON sous forme de texte
 * (une chaîne qui contient du JSON) et une version "1.0" au lieu de 1.
 * Les messages au format simple (tests à la main) marchent aussi.
 */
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
    public void onOrderEvent(Message message) {
        JsonNode event = objectMapper.readTree(message.getBody());
        if (event.isString()) {                       // JSON encodé deux fois : on l'ouvre une 2e fois
            event = objectMapper.readTree(event.stringValue());
        }

        String type = event.path("eventType").asString("");
        JsonNode payload = event.path("payload");
        log.info("Événement reçu : {} (commande {})", type, payload.path("orderId").asString("?"));

        switch (type) {
            case EventTypes.ORDER_CONFIRMED ->
                    stockService.onOrderConfirmed(objectMapper.treeToValue(payload, OrderConfirmedPayload.class));
            case EventTypes.ORDER_CANCELLED ->
                    stockService.onOrderCancelled(objectMapper.treeToValue(payload, OrderCancelledPayload.class));
            default -> throw new AmqpRejectAndDontRequeueException("Événement inattendu : " + type);
        }
    }
}