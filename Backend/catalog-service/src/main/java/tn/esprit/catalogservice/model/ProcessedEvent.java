package tn.esprit.catalogservice.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import tn.esprit.catalogservice.event.OrderItemPayload;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "processed_events")
public class ProcessedEvent {
    @Id
    private String id;
    private String eventType;
    private Instant processedAt;
    private List<OrderItemPayload> items = new ArrayList<>();

    public ProcessedEvent() {}

    public ProcessedEvent(String id, String eventType, List<OrderItemPayload> items) {
        this.id = id;
        this.eventType = eventType;
        this.processedAt = Instant.now();
        this.items = items != null ? items : new ArrayList<>();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public Instant getProcessedAt() { return processedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }
    public List<OrderItemPayload> getItems() { return items; }
    public void setItems(List<OrderItemPayload> items) { this.items = items; }
}