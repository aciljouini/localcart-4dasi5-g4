package tn.esprit.catalogservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tn.esprit.catalogservice.config.RabbitMQConfig;
import tn.esprit.catalogservice.event.EventEnvelope;
import tn.esprit.catalogservice.event.EventTypes;
import tn.esprit.catalogservice.event.LowStockPayload;
import tn.esprit.catalogservice.event.ProductEventPayload;
import tn.esprit.catalogservice.model.Product;

/** PRODUCTEUR : publie ProductCreated, ProductUpdated et LowStock. */
@Component
public class CatalogEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CatalogEventPublisher.class);
    private final RabbitTemplate rabbitTemplate;

    public CatalogEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishProductCreated(Product p, String categoryName) {
        publish(EventTypes.PRODUCT_CREATED, toPayload(p, categoryName));
    }

    public void publishProductUpdated(Product p, String categoryName) {
        publish(EventTypes.PRODUCT_UPDATED, toPayload(p, categoryName));
    }

    public void publishLowStock(Product p) {
        publish(EventTypes.LOW_STOCK, new LowStockPayload(p.getId(), p.getSellerId(), p.getName(), p.getStock()));
    }

    private void publish(String eventType, Object payload) {
        var event = EventEnvelope.of(eventType, payload);
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, eventType, event);
            log.info("Événement publié : {} ({})", eventType, event.eventId());
        } catch (AmqpException e) {
            log.error("Impossible de publier {} : {}", eventType, e.getMessage());
        }
    }

    private ProductEventPayload toPayload(Product p, String categoryName) {
        String firstImage = p.getImageUrls() == null || p.getImageUrls().isEmpty() ? null : p.getImageUrls().get(0);
        return new ProductEventPayload(p.getId(), p.getSellerId(), p.getName(), p.getDescription(),
                categoryName, p.getPrice(), p.getAttributes(), firstImage, p.isActive());
    }
}