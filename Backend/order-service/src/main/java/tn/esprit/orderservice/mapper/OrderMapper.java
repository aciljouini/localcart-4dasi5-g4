package tn.esprit.orderservice.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.orderservice.dto.response.OrderItemResponse;
import tn.esprit.orderservice.dto.response.OrderResponse;
import tn.esprit.orderservice.entity.Order;
import tn.esprit.orderservice.entity.OrderItem;

import java.util.stream.Collectors;

/**
 * Mapper pour convertir les entités Order en DTOs.
 */
@Component
public class OrderMapper {

    /**
     * Convertit une commande en réponse DTO.
     */
    public OrderResponse toResponse(Order order) {
        return OrderResponse.builder()
                .id(order.getId())
                .customerId(order.getCustomerId())
                .deliveryAddress(order.getDeliveryAddress())
                .totalAmount(order.getTotalAmount())
                .status(order.getStatus())
                .items(order.getItems().stream()
                        .map(this::toItemResponse)
                        .collect(Collectors.toList()))
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .confirmedAt(order.getConfirmedAt())
                .shippedAt(order.getShippedAt())
                .deliveredAt(order.getDeliveredAt())
                .cancelledAt(order.getCancelledAt())
                .cancellationReason(order.getCancellationReason())
                .build();
    }

    /**
     * Convertit un article de commande en réponse DTO.
     */
    public OrderItemResponse toItemResponse(OrderItem item) {
        return OrderItemResponse.builder()
                .id(item.getId())
                .productId(item.getProductId())
                .sellerId(item.getSellerId())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .subtotal(item.getSubtotal())
                .build();
    }
}
