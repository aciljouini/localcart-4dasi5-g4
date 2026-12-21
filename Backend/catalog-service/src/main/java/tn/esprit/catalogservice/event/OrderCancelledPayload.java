package tn.esprit.catalogservice.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderCancelledPayload(String orderId, String customerId, List<OrderItemPayload> items) {}