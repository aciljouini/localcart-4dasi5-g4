package tn.esprit.catalogservice.event;

import java.util.Map;

public record ProductEventPayload(
        String productId,
        String sellerId,
        String name,
        String description,
        String category,
        double price,
        Map<String, Object> attributes,
        String imageUrl,
        boolean active
) {}