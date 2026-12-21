package tn.esprit.catalogservice.event;

public record OrderItemPayload(String productId, String sellerId, int quantity, Double unitPrice) {}