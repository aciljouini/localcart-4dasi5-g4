package tn.esprit.catalogservice.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderConfirmedPayload(
        String orderId,
        String customerId,
        List<String> sellerIds,
        List<OrderItemPayload> items,
        Double totalAmount,
        String confirmedAt
) {}