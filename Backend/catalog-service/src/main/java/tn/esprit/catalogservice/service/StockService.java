package tn.esprit.catalogservice.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import tn.esprit.catalogservice.event.EventTypes;
import tn.esprit.catalogservice.event.OrderCancelledPayload;
import tn.esprit.catalogservice.event.OrderConfirmedPayload;
import tn.esprit.catalogservice.event.OrderItemPayload;
import tn.esprit.catalogservice.messaging.CatalogEventPublisher;
import tn.esprit.catalogservice.model.ProcessedEvent;
import tn.esprit.catalogservice.model.Product;
import tn.esprit.catalogservice.repository.ProcessedEventRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class StockService {

    private static final Logger log = LoggerFactory.getLogger(StockService.class);

    private final MongoTemplate mongoTemplate;
    private final ProcessedEventRepository processedEvents;
    private final CatalogEventPublisher publisher;
    private final int lowStockThreshold;

    public StockService(MongoTemplate mongoTemplate, ProcessedEventRepository processedEvents,
                        CatalogEventPublisher publisher,
                        @Value("${catalog.stock.low-threshold:5}") int lowStockThreshold) {
        this.mongoTemplate = mongoTemplate;
        this.processedEvents = processedEvents;
        this.publisher = publisher;
        this.lowStockThreshold = lowStockThreshold;
    }

    /** OrderConfirmed (MS3) : baisse le stock */
    public void onOrderConfirmed(OrderConfirmedPayload order) {
        String key = EventTypes.ORDER_CONFIRMED + ":" + order.orderId();
        if (processedEvents.existsById(key)) {
            log.info("OrderConfirmed {} déjà traité, ignoré", order.orderId());
            return;
        }
        List<OrderItemPayload> decreased = new ArrayList<>();
        List<OrderItemPayload> items = order.items() != null ? order.items() : List.of();
        for (OrderItemPayload item : items) {
            Product updated = decrease(item.productId(), item.quantity());
            if (updated == null) {
                log.warn("Stock insuffisant ou produit inconnu {} pour la commande {}", item.productId(), order.orderId());
                continue;
            }
            decreased.add(item);
            if (updated.getStock() <= lowStockThreshold) {
                publisher.publishLowStock(updated);
            }
        }
        processedEvents.save(new ProcessedEvent(key, EventTypes.ORDER_CONFIRMED, decreased));
    }

    /** OrderCancelled (MS3) : remet le stock */
    public void onOrderCancelled(OrderCancelledPayload order) {
        String key = EventTypes.ORDER_CANCELLED + ":" + order.orderId();
        if (processedEvents.existsById(key)) {
            log.info("OrderCancelled {} déjà traité, ignoré", order.orderId());
            return;
        }
        Optional<ProcessedEvent> confirmed =
                processedEvents.findById(EventTypes.ORDER_CONFIRMED + ":" + order.orderId());
        if (confirmed.isEmpty()) {
            log.info("Commande {} annulée avant confirmation : rien à remettre", order.orderId());
        } else {
            for (OrderItemPayload item : confirmed.get().getItems()) {
                increase(item.productId(), item.quantity());
            }
        }
        processedEvents.save(new ProcessedEvent(key, EventTypes.ORDER_CANCELLED, List.of()));
    }

    private Product decrease(String productId, int quantity) {
        Query q = new Query(Criteria.where("_id").is(productId).and("stock").gte(quantity));
        Update u = new Update().inc("stock", -quantity);
        return mongoTemplate.findAndModify(q, u, FindAndModifyOptions.options().returnNew(true), Product.class);
    }

    private void increase(String productId, int quantity) {
        Query q = new Query(Criteria.where("_id").is(productId));
        mongoTemplate.updateFirst(q, new Update().inc("stock", quantity), Product.class);
    }
}