package tn.esprit.catalogservice.event;

public record LowStockPayload(String productId, String sellerId, String name, int remaining) {}